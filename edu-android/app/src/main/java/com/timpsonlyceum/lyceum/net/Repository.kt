package com.timpsonlyceum.lyceum.net

import com.timpsonlyceum.lyceum.model.*
import com.timpsonlyceum.lyceum.offline.WriteQueue
import com.timpsonlyceum.lyceum.ui.Celebrations
import java.net.URLEncoder

/**
 * Every call the app makes, in one place, so a path or a body shape is written
 * once. Mirrors the endpoints the iOS app uses against
 * edu-web/app/api/mobile/v1.
 *
 * `auth = false` marks the endpoints that are public. That flag is not a
 * convenience: it is what lets the whole browse half of the app work with no
 * account, which is the behaviour App Review required under 5.1.1.
 */
object Repository {
    private val json = ApiClient.json
    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    // ---- catalog (public) ----

    suspend fun courses(): CoursesResponse =
        ApiClient.get("/courses", CoursesResponse.serializer(), auth = false)

    suspend fun categories(): CategoriesResponse =
        ApiClient.get("/categories", CategoriesResponse.serializer(), auth = false)

    suspend fun category(slug: String): CategoryDetailResponse =
        ApiClient.get("/categories/$slug", CategoryDetailResponse.serializer(), auth = false)

    // These three are public routes that personalise when a token is present
    // (course `viewer`, lecture `watched`, problem-set `homework`), so they send the
    // token like iOS does. Signed out there is no token and no header — still public.

    suspend fun course(courseId: String): CourseDetailResponse =
        ApiClient.get("/courses/$courseId", CourseDetailResponse.serializer())

    /** iOS re-reads the lecture with `auth = false` only to refresh the Hall of Aces. */
    suspend fun video(courseId: String, videoId: String, auth: Boolean = true): VideoDetailResponse =
        ApiClient.get("/courses/$courseId/videos/$videoId", VideoDetailResponse.serializer(), auth = auth)

    suspend fun problemSet(courseId: String, problemSetId: String): ProblemSetDetailResponse =
        ApiClient.get("/courses/$courseId/problems/$problemSetId", ProblemSetDetailResponse.serializer())

    /** The course review pool: every lecture-quiz question, then the course test (CourseReviewView). */
    suspend fun courseReviewPool(courseId: String): ReviewPoolResponse =
        ApiClient.get("/quiz?reviewCourseId=${enc(courseId)}", ReviewPoolResponse.serializer(), auth = false)

    /** Site-wide announcements, or one course's when [courseId] is given (LearnView, CourseDetailView). */
    suspend fun announcements(courseId: String? = null): AnnouncementsResponse = ApiClient.get(
        if (courseId == null) "/announcements" else "/announcements?courseId=${enc(courseId)}",
        AnnouncementsResponse.serializer(),
        auth = false,
    )

    /** One scholar's page, the web /leaderboard/[handle] (ScholarProfileView). */
    suspend fun scholar(handle: String): ScholarProfileResponse =
        ApiClient.get("/scholars/${enc(handle).replace("+", "%20")}", ScholarProfileResponse.serializer())

    suspend fun courseTest(courseId: String): QuizResponse =
        ApiClient.get("/quiz?courseId=$courseId", QuizResponse.serializer(), auth = false)

    suspend fun search(query: String): SearchResults =
        ApiClient.get("/search?q=${enc(query)}", SearchResults.serializer(), auth = false)

    suspend fun courseMap(): CourseMapResponse =
        ApiClient.get("/map", CourseMapResponse.serializer(), auth = false)

    /** Signed in, the token goes along so the server ranks this student's own row live. */
    suspend fun leaderboard(): LeaderboardResponse =
        ApiClient.get("/leaderboard", LeaderboardResponse.serializer())

    // ---- account ----

    suspend fun login(email: String, password: String): AuthResponse = ApiClient.post(
        "/auth/login",
        json.encodeToString(CredentialsBody.serializer(), CredentialsBody(email, password)),
        AuthResponse.serializer(),
        auth = false,
    )

    suspend fun register(name: String, email: String, password: String): AuthResponse = ApiClient.post(
        "/auth/register",
        json.encodeToString(RegisterBody.serializer(), RegisterBody(name, email, password)),
        AuthResponse.serializer(),
        auth = false,
    )

    suspend fun logout(refreshToken: String): OkResponse = ApiClient.post(
        "/auth/logout",
        json.encodeToString(RefreshTokenBody.serializer(), RefreshTokenBody(refreshToken)),
        OkResponse.serializer(),
        auth = false,
    )

    suspend fun me(): MeResponse = ApiClient.get("/me", MeResponse.serializer()).also { me ->
        // Remembered so Progress still shows the assigned @handle with no connection.
        me.handlePlaceholder?.let { TokenStore.saveHandlePlaceholder(it, me.user.id) }
    }

    /**
     * Permanently deletes the account, server-side. No body: Guideline 5.1.1(v)
     * forbids requiring a password to complete deletion, so the server no longer
     * asks for one and the app's typed DELETE confirmation is the guard.
     */
    suspend fun deleteAccount(): DeletedResponse = ApiClient.delete(
        "/me",
        null,
        DeletedResponse.serializer(),
    )

    suspend fun setHandle(handle: String): HandleResponse = ApiClient.put(
        "/me/handle",
        json.encodeToString(HandleBody.serializer(), HandleBody(handle)),
        HandleResponse.serializer(),
    )

    suspend fun badges(): BadgesResponse = ApiClient.get("/me/badges", BadgesResponse.serializer())

    suspend fun progress(): ProgressResponse = ApiClient.get("/me/progress", ProgressResponse.serializer())

    suspend fun lessons(): LessonsResponse = ApiClient.get("/me/lessons", LessonsResponse.serializer())

    // ---- live class ----

    /** Join a live class with the instructor's code (CourseDetailView's register card). */
    suspend fun registerForClass(code: String): RegisterResponse = ApiClient.post(
        "/me/classes/register",
        json.encodeToString(RegisterCodeBody.serializer(), RegisterCodeBody(code)),
        RegisterResponse.serializer(),
    )

    /** One class: grade breakdown, custom categories, homework, quiz/test bests (ClassHubView). */
    suspend fun classHub(sectionId: String): ClassHub =
        ApiClient.get("/me/classes/$sectionId", ClassHub.serializer())

    /** A class's homework alone. The class hub already carries it; kept for parity with the route. */
    suspend fun classAssignments(sectionId: String): ClassAssignmentsResponse =
        ApiClient.get("/me/classes/$sectionId/assignments", ClassAssignmentsResponse.serializer())

    /**
     * Submit (or resubmit) a link to a problem-set assignment (AssignmentDetailView).
     * Confirmed, not queued: the student sees it succeed or sees the error.
     */
    suspend fun submitAssignment(assignmentId: String, url: String): SubmitResponse = ApiClient.post(
        "/assignments/$assignmentId/submit",
        json.encodeToString(SubmitAssignmentBody.serializer(), SubmitAssignmentBody(url)),
        SubmitResponse.serializer(),
    )

    // ---- writes ----
    //
    // Engagement writes go through [WriteQueue]: it posts now and, when offline or on
    // a transient failure, persists the request to replay on reconnect. Each body
    // carries its own clientId, so a replay is deduped server-side rather than
    // double-counted. This closes the parity gap with iOS, where a drill finished
    // offline is kept and replayed rather than dropped.

    suspend fun recordQuizAttempt(body: QuizAttemptBody): WriteResult? = WriteQueue.submit(
        "/quiz/attempt",
        json.encodeToString(QuizAttemptBody.serializer(), body),
        body.clientId,
    )

    suspend fun recordVideoWatched(body: VideoWatchedBody): WriteResult? = WriteQueue.submit(
        "/progress/video-watched",
        json.encodeToString(VideoWatchedBody.serializer(), body),
        body.clientId,
    )

    suspend fun recordDrillSession(body: DrillSessionBody): WriteResult? = WriteQueue.submit(
        "/drills/session",
        json.encodeToString(DrillSessionBody.serializer(), body),
        body.clientId,
    )

    // ---- spaced repetition ----

    suspend fun reviewDeck(): ReviewDeckResponse =
        ApiClient.get("/review/deck", ReviewDeckResponse.serializer())

    suspend fun gradeReview(body: ReviewGradeBody): WriteResult? = WriteQueue.submit(
        "/review/grade",
        json.encodeToString(ReviewGradeBody.serializer(), body),
        body.clientId,
    )

    /** Daily review done; celebrates any badge it unlocked (ReviewView). */
    suspend fun finishReview(): WriteResult =
        ApiClient.post("/review/finish", "{}", WriteResult.serializer())
            .also { Celebrations.celebrate(it.badges) }

    /**
     * Course review cleared — [perfect] when there were no stumbles. Celebrates any
     * badge it unlocked (CourseReviewView). Signed in only.
     */
    suspend fun reviewCleared(courseId: String, perfect: Boolean): BadgesResponse = ApiClient.post(
        "/courses/$courseId/review-cleared",
        json.encodeToString(ReviewClearedBody.serializer(), ReviewClearedBody(perfect)),
        BadgesResponse.serializer(),
    ).also { Celebrations.celebrate(it.badges) }

    // ---- lecture discussion ----
    // Off in 1.0 on iOS (no report/block, so Guideline 1.2 applies); the calls are
    // kept so turning the feature on is a UI change, not a networking one.

    // Signed in, the token goes along: the server leaves out authors this viewer has
    // blocked, so a block holds after a reload (signed out, the read is anonymous).
    suspend fun comments(videoId: String): CommentsResponse =
        ApiClient.get("/comments?videoId=${enc(videoId)}", CommentsResponse.serializer())

    suspend fun addComment(body: NewCommentBody): EmptyResponse = ApiClient.post(
        "/comments",
        json.encodeToString(NewCommentBody.serializer(), body),
        EmptyResponse.serializer(),
    )

    suspend fun deleteComment(id: String): DeleteCommentResult =
        ApiClient.delete("/comments/$id", null, DeleteCommentResult.serializer())

    /** Report a comment for moderation; [reason] is a [ReportReason] value. */
    suspend fun reportComment(commentId: String, reason: String, note: String? = null): ModerationAck = ApiClient.post(
        "/comments/$commentId/report",
        json.encodeToString(ReportCommentBody.serializer(), ReportCommentBody(reason, note)),
        ModerationAck.serializer(),
    )

    suspend fun blockUser(userId: String): ModerationAck = ApiClient.post(
        "/blocks",
        json.encodeToString(BlockUserBody.serializer(), BlockUserBody(userId)),
        ModerationAck.serializer(),
    )

    suspend fun unblockUser(userId: String): ModerationAck = ApiClient.delete(
        "/blocks",
        json.encodeToString(BlockUserBody.serializer(), BlockUserBody(userId)),
        ModerationAck.serializer(),
    )
}
