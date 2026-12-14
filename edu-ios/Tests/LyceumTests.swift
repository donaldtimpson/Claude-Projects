import XCTest
import SwiftUI
@testable import Lyceum

final class LyceumTests: XCTestCase {

    func testArithmeticDrillProducesSolvableNumericProblems() {
        for _ in 0..<100 {
            let problem = DrillCatalog.arithmetic.generate(2)
            guard case let .numeric(answer, unit) = problem.input else {
                return XCTFail("arithmetic drill should produce a numeric problem")
            }
            XCTAssertNil(unit, "arithmetic answers are bare integers")
            XCTAssertGreaterThan(abs(answer), 0)
            XCTAssertFalse(problem.prompt.isEmpty)
        }
    }

    func testUnitCircleChoiceIndexIsValid() {
        for _ in 0..<100 {
            let problem = DrillCatalog.unitCircle.generate(1)
            guard case let .choice(options, index) = problem.input else {
                return XCTFail("unit-circle drill should produce a choice problem")
            }
            XCTAssertTrue(options.indices.contains(index))
        }
    }

    // The vectors drill asks for ONE component as multiple choice (it used to take both x and
    // y as typed fields, which is what this test was written against and why it stopped
    // compiling). Every option must be a distinct exact value with the answer among them.
    func testVectorComponentsAreDistinctExactChoices() {
        for _ in 0..<50 {
            let problem = DrillCatalog.vectors.generate(2)
            guard case let .choice(options, index) = problem.input else {
                return XCTFail("vectors drill should produce a choice problem")
            }
            XCTAssertEqual(options.count, 4)
            XCTAssertTrue(options.indices.contains(index))
            XCTAssertEqual(Set(options).count, options.count, "options must not repeat: \(options)")
            XCTAssertFalse(problem.prompt.isEmpty)
        }
    }

    func testClientIdIsUnique() {
        XCTAssertNotEqual(makeClientId(), makeClientId())
    }

    func testCourseListItemDecoding() throws {
        let json = Data("""
        {"id":"c1","title":"Calculus","description":"","thumbnailUrl":"",
         "videoCount":3,"isCurrent":true,"updatedAt":"2026-01-01T00:00:00Z"}
        """.utf8)
        let course = try JSONDecoder().decode(CourseListItem.self, from: json)
        XCTAssertEqual(course.id, "c1")
        XCTAssertEqual(course.videoCount, 3)
        XCTAssertTrue(course.isCurrent)
    }

    func testWriteResultDecoding() throws {
        let json = Data(#"{"duplicate":false,"badges":[]}"#.utf8)
        let result = try JSONDecoder().decode(WriteResult.self, from: json)
        XCTAssertFalse(result.duplicate)
        XCTAssertTrue(result.badges.isEmpty)
    }

    // Regression: Learn has to keep reaching new material on a large pool. Restoring every
    // partially-known item as a "learning" card used to fill the introduction cap on the very
    // first card of a resumed session, so a big deck (Hard) re-drilled only the handful already
    // started on Easy and introduced nothing new — 1, 4, then 0 new items over 360 simulated cards.
    @MainActor
    func testLearnIntroducesNewItemsOnAResumedLargePool() {
        let user = "test-learn-resume", slug = "grammar-gauntlet"
        guard let def = DrillCatalog.drill(slug: slug), let pool = def.poolItems?(3), pool.count > 100 else {
            return XCTFail("expected a large Learn pool for \(slug)")
        }
        let mastery = DrillMastery.shared
        mastery.purgeAll()
        defer { mastery.purgeAll() }

        // Prior sessions left 20 items partially known — the state that used to starve the queue.
        let known = Set(pool.prefix(20))
        for id in known { mastery.grade(userId: user, slug: slug, item: id, correct: true) }

        let session = LearnSession(userId: user, slug: slug, items: pool)
        var introduced = Set<String>()
        for _ in 0..<120 {
            guard let id = session.next() else { return XCTFail("Learn session ended; it should not") }
            if !known.contains(id) { introduced.insert(id) }
            session.grade(correct: true)
        }
        XCTAssertGreaterThan(introduced.count, 5,
                             "Learn introduced only \(introduced.count) new items in 120 cards")
    }

    // The bar reads partial credit, so it moves on every correct answer rather than once per
    // five. On a 601-item pool, mastered-only progress sits at 0 long enough to look broken.
    @MainActor
    func testMasteryProgressGivesPartialCredit() {
        let user = "test-progress", slug = "lesson-01"
        let mastery = DrillMastery.shared
        mastery.purgeAll()
        defer { mastery.purgeAll() }

        let items = ["a", "b", "c", "d"]
        XCTAssertEqual(mastery.progress(userId: user, slug: slug, items: items), 0)
        mastery.grade(userId: user, slug: slug, item: "a", correct: true)   // box 1 of 5, 1 of 4 items
        XCTAssertEqual(mastery.progress(userId: user, slug: slug, items: items), 1.0 / 20.0, accuracy: 1e-9)
        XCTAssertEqual(mastery.masteredCount(userId: user, slug: slug, items: items), 0)

        for _ in 0..<4 { mastery.grade(userId: user, slug: slug, item: "a", correct: true) }
        XCTAssertEqual(mastery.progress(userId: user, slug: slug, items: items), 5.0 / 20.0, accuracy: 1e-9)
        XCTAssertEqual(mastery.masteredCount(userId: user, slug: slug, items: items), 1)
    }

    // lessonSlugs is optional so an app build newer than the server still decodes.
    // The lecture screen reads it to show linked lesson drills in Practice; a server
    // that predates the field must not break the whole lecture payload.
    func testVideoDetailDecodesWithAndWithoutLessonSlugs() throws {
        let base = """
        {"video":{"id":"v1","youtubeVideoId":"yt1","title":"Lesson 1","description":"",
                  "position":0,"durationSeconds":1843,"updatedAt":"2026-08-27T00:00:00Z"},
         "note":null,"quiz":[],"aces":[]
        """
        let older = try JSONDecoder().decode(
            VideoDetailResponse.self, from: Data((base + "}").utf8))
        XCTAssertNil(older.lessonSlugs, "a server without the field should decode, not throw")
        XCTAssertEqual(older.video.title, "Lesson 1")

        let newer = try JSONDecoder().decode(
            VideoDetailResponse.self,
            from: Data((base + ",\"lessonSlugs\":[\"lesson-01\",\"nope-99\"]}").utf8))
        XCTAssertEqual(newer.lessonSlugs, ["lesson-01", "nope-99"])
        // Unknown slugs are dropped rather than rendering a row that can't open.
        let resolved = (newer.lessonSlugs ?? []).compactMap { DrillCatalog.drill(slug: $0) }
        XCTAssertEqual(resolved.map(\.slug), ["lesson-01"])
        XCTAssertEqual(resolved.first?.title, "Lesson 1 · Foundations")
    }

    // The Progress screen's payload, captured from a real /me/progress response. The
    // percentages are genuinely nil when a category has no data yet — the screen must
    // show those as "—" (pending), never as 0%, which would read as a failing grade.
    func testProgressResponseDecodesWithPendingCategories() throws {
        let json = """
        {"classes":[{"sectionId":"s1","sectionName":"PHY II - Summer 2026",
          "courseId":"c1","courseTitle":"University Physics II",
          "currentGrade":49.09090909090909,"attendancePct":18.181818181818183,
          "quizAvgPct":80,"hwPct":null,"testPct":null,"midtermPct":null,"finalPct":null,
          "watchedCount":2,"totalLectures":11,"quizzesTaken":1,"totalQuizzes":11,
          "hwGradedCount":0,"totalAssignments":16,"hasTest":false,
          "weights":{"attendance":10,"quizzes":10,"test":5,"homework":25,"midterm":25,"final":25}}],
         "inProgress":[{"id":"c1","title":"University Physics II","watchedCount":2,"totalCount":11}],
         "completed":[]}
        """
        let res = try JSONDecoder().decode(ProgressResponse.self, from: Data(json.utf8))
        let c = try XCTUnwrap(res.classes.first)
        XCTAssertNil(c.hwPct, "a category with no data must stay nil, not decode to 0")
        XCTAssertEqual(ProfileView.pct(c.hwPct), "—")
        XCTAssertEqual(ProfileView.pct(c.currentGrade), "49%")
        XCTAssertEqual(ProfileView.pct(c.quizAvgPct), "80%")

        // Six categories, in the web's order, each carrying its weight and denominator.
        XCTAssertEqual(c.breakdown.map(\.label),
                       ["Attendance", "Quizzes", "Homework", "Course Test", "Midterm", "Final"])
        XCTAssertEqual(c.breakdown.map(\.weight).reduce(0, +), 100)
        XCTAssertEqual(c.breakdown.first?.detail, "2/11 lectures")

        let p = try XCTUnwrap(res.inProgress.first)
        XCTAssertEqual(p.fraction, 2.0 / 11.0, accuracy: 1e-9)
        XCTAssertTrue(res.completed.isEmpty)
    }

    /// A link that changes a tab's stack builds a new one (fresh destinations, not the
    /// old lecture handed a new route); the same link again leaves it alone.
    @MainActor
    func testLinksReplaceTheStackOnlyWhenThePathChanges() throws {
        let router = Router()
        let course = "cmr6plbkh0000jg044yr526qd"
        router.open(try XCTUnwrap(URL(string: "lyceum://courses/\(course)/lectureA")))
        XCTAssertEqual(router.tab, .courses)
        XCTAssertEqual(router.courses.count, 2)
        let first = router.stackID[.courses, default: 0]

        router.open(try XCTUnwrap(URL(string: "lyceum://courses/\(course)/lectureA")))
        XCTAssertEqual(router.stackID[.courses, default: 0], first, "same link, same stack")

        router.open(try XCTUnwrap(URL(string: "lyceum://courses/\(course)/lectureB")))
        XCTAssertEqual(router.stackID[.courses, default: 0], first + 1, "another lecture, new stack")

        router.open(try XCTUnwrap(URL(string: "lyceum://settings")))
        XCTAssertEqual(router.tab, .progress)
        XCTAssertEqual(router.progress.count, 1)
        router.replace(.progress, with: NavigationPath())  // signing out on Settings
        XCTAssertTrue(router.progress.isEmpty)
        XCTAssertEqual(router.stackID[.progress, default: 0], 2)
    }
}
