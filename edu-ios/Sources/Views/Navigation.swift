import SwiftUI

// One place for navigation: the tabs, each tab's stack, every route type the app
// pushes, and deep links.
//
// Every destination is registered once, at the root of each tab's stack, via
// `.lyceumDestinations()`. Any screen can then push any route by value (a course
// page linking to a lecture, a lecture to a problem set, a problem set to its
// homework) without each screen re-registering what it can reach.

struct CourseRoute: Hashable {
    let courseId: String
}

struct CourseReviewRoute: Hashable {
    let courseId: String
    let title: String
}

struct ScholarRoute: Hashable {
    let handle: String
}

struct SettingsRoute: Hashable {}

enum AppTab: Hashable {
    case courses, review, drills, progress
}

@MainActor
final class Router: ObservableObject {
    @Published var tab: AppTab = .courses
    @Published var courses = NavigationPath()
    @Published var review = NavigationPath()
    @Published var drills = NavigationPath()
    @Published var progress = NavigationPath()
    /// Each tab's stack identity. A link (or signing out on Settings) replaces a tab's
    /// whole stack, and it does so by building a new NavigationStack rather than
    /// rewriting the live one's path. Rewritten in place, SwiftUI kept the destinations
    /// it already had at each depth and handed them the new route: a link from one
    /// lecture to another left the old lecture on screen (its @State, its loaded
    /// detail), and now and then the screen came up blank under a bare system title
    /// until the link was opened again.
    @Published private(set) var stackID: [AppTab: Int] = [:]
    /// The drill running in the full-screen cover above the tabs, wherever it was opened
    /// from (the Drills tab, a lecture, an assignment). RootView presents it from OUTSIDE
    /// the TabView: a cover presented from inside a tab was torn down and re-presented
    /// when the appearance changed (light ↔ dark, from Settings or the system), and the
    /// re-created DrillRunnerView started over at its setup screen mid-drill.
    @Published var activeDrill: ActiveDrill?

    /// Opens a link to the site or the app's own scheme, mirroring the web's paths:
    ///   /courses/{id}, /courses/{id}/{videoId}, /courses/{id}/problems/{psId},
    ///   /courses/{id}/test, /courses/{id}/review, /dashboard, /dashboard/class/{id},
    ///   /review, /drills, /leaderboard, /leaderboard/{handle}, /map
    /// Accepts lyceum://courses/… (host = first segment) and https://…/courses/….
    func open(_ url: URL) {
        var parts = url.pathComponents.filter { $0 != "/" }
        if url.scheme == "lyceum", let host = url.host() { parts.insert(host, at: 0) }
        guard let head = parts.first else { return }
        // A link closes a running drill; otherwise the link's screen opened underneath
        // and the drill stayed on top (Android closes it too).
        activeDrill = nil

        switch head {
        case "courses":
            guard parts.count >= 2 else { replace(.courses, with: NavigationPath()); return }
            let courseId = parts[1]
            var path = NavigationPath()
            path.append(CourseRoute(courseId: courseId))
            if parts.count >= 4, parts[2] == "problems" {
                path.append(ProblemSetRoute(courseId: courseId, problemSetId: parts[3], title: "Problem set"))
            } else if parts.count >= 3, parts[2] == "test" {
                path.append(CourseTestRoute(courseId: courseId, title: "Course Test"))
            } else if parts.count >= 3, parts[2] == "review" {
                path.append(CourseReviewRoute(courseId: courseId, title: "Course Review"))
            } else if parts.count >= 3 {
                path.append(LectureRoute(courseId: courseId, videoId: parts[2], title: "Lecture"))
            }
            replace(.courses, with: path)
        case "dashboard":
            var path = NavigationPath()
            if parts.count >= 3, parts[1] == "class" {
                path.append(ClassRoute(sectionId: parts[2], sectionName: "Class", courseTitle: ""))
            }
            replace(.progress, with: path)
        // Like every other link (and Android's DeepLinks.follow), these land on the
        // tab's root: a link to Drills opened from inside a category used to leave
        // you in that category.
        case "review":
            replace(.review, with: NavigationPath())
        case "drills":
            replace(.drills, with: NavigationPath())
        case "leaderboard":
            var path = NavigationPath()
            path.append(LeaderboardRoute())
            if parts.count >= 2 { path.append(ScholarRoute(handle: parts[1])) }
            replace(.courses, with: path)
        case "map":
            var path = NavigationPath()
            path.append(CourseMapRoute())
            replace(.courses, with: path)
        case "settings":
            var path = NavigationPath()
            path.append(SettingsRoute())
            replace(.progress, with: path)
        default:
            break
        }
    }

    /// Shows `tab` with exactly `path`. An unchanged path is left alone (a second tap on
    /// the same link keeps its scroll position); any other gets a fresh stack.
    func replace(_ tab: AppTab, with path: NavigationPath) {
        self.tab = tab
        guard self[tab] != path else { return }
        stackID[tab, default: 0] += 1
        self[tab] = path
    }

    private subscript(tab: AppTab) -> NavigationPath {
        get {
            switch tab {
            case .courses: courses
            case .review: review
            case .drills: drills
            case .progress: progress
            }
        }
        set {
            switch tab {
            case .courses: courses = newValue
            case .review: review = newValue
            case .drills: drills = newValue
            case .progress: progress = newValue
            }
        }
    }
}

struct LeaderboardRoute: Hashable {}
struct CourseMapRoute: Hashable {}
/// A value route (not a destination closure) so the stack path holds it and a
/// lyceum:// link can pop it like any other screen.
struct AchievementsRoute: Hashable { let badges: [Badge] }

extension View {
    /// Registers every route the app can push. Apply once at the root of each tab's stack.
    func lyceumDestinations() -> some View {
        self
            .navigationDestination(for: CourseRoute.self) { CourseDetailView(courseId: $0.courseId) }
            .navigationDestination(for: CourseListItem.self) { CourseDetailView(courseId: $0.id) }
            .navigationDestination(for: CourseHit.self) { CourseDetailView(courseId: $0.id) }
            .navigationDestination(for: CourseRef.self) { CourseDetailView(courseId: $0.id) }
            .navigationDestination(for: CourseOffering.self) { CourseDetailView(courseId: $0.id) }
            .navigationDestination(for: CategoryItem.self) { CategoryView(category: $0) }
            .navigationDestination(for: LectureRoute.self) { LectureView(route: $0) }
            .navigationDestination(for: LectureHit.self) { hit in
                LectureView(route: LectureRoute(courseId: hit.courseId, videoId: hit.videoId, title: hit.title,
                                                startSeconds: hit.startSeconds))
            }
            .navigationDestination(for: ProblemSetRoute.self) { ProblemSetView(route: $0) }
            .navigationDestination(for: CourseTestRoute.self) {
                CourseTestView(courseId: $0.courseId, courseTitle: $0.title)
            }
            .navigationDestination(for: CourseReviewRoute.self) { CourseReviewView(route: $0) }
            .navigationDestination(for: SyllabusRoute.self) { SyllabusView(title: $0.title, markdown: $0.markdown) }
            .navigationDestination(for: ClassRoute.self) { ClassHubView(route: $0) }
            .navigationDestination(for: AssignmentRoute.self) { AssignmentDetailView(route: $0) }
            .navigationDestination(for: LeaderboardRoute.self) { _ in ScholarsView() }
            .navigationDestination(for: ScholarRoute.self) { ScholarProfileView(handle: $0.handle) }
            .navigationDestination(for: CourseMapRoute.self) { _ in CourseMapView() }
            .navigationDestination(for: SettingsRoute.self) { _ in SettingsView() }
            .navigationDestination(for: AchievementsRoute.self) { AchievementsView(badges: $0.badges) }
    }
}
