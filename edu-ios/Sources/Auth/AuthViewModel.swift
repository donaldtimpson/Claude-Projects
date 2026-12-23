import Foundation

@MainActor
final class AuthViewModel: ObservableObject {
    @Published var user: AuthUser? {
        didSet { if let user { TokenStore.user = user } }
    }
    @Published var loading = true

    var isSignedIn: Bool { user != nil }

    func bootstrap() async {
        #if DEBUG
        // The signed-out UI tests need a deterministic anonymous start. A simulator's
        // Keychain survives uninstalling the app, so a token left by an earlier manual
        // sign-in would otherwise quietly sign the test in and it would assert against
        // the wrong state. DEBUG-only; never present in a shipped build.
        if ProcessInfo.processInfo.environment["UI_TEST_ANONYMOUS"] == "1" {
            TokenStore.clear()
            user = nil
            loading = false
            return
        }
        // Simulator screenshots of signed-in screens: seed a minted access token.
        #if targetEnvironment(simulator)
        if let token = ProcessInfo.processInfo.environment["DEBUG_ACCESS_TOKEN"], !token.isEmpty {
            TokenStore.save(access: token, refresh: "")
        }
        #endif
        #endif
        guard TokenStore.accessToken != nil else {
            user = nil
            loading = false
            return
        }
        do {
            let me: MeResponse = try await APIClient.shared.get("/me")
            user = me.user
            if let placeholder = me.handlePlaceholder { TokenStore.saveHandlePlaceholder(placeholder, for: me.user.id) }
        } catch let e as APIError where (400..<500).contains(e.status) {
            // A refresh the server turned down (a deleted account, a revoked session)
            // has already cleared the tokens: signed out. A 401 with the tokens still
            // here means the refresh never got an answer: keep the student.
            user = (e.status == 401 && TokenStore.accessToken != nil) ? TokenStore.user : nil
        } catch {
            // No answer (offline, a server error): still the student who signed in.
            user = TokenStore.user
        }
        loading = false
    }

    func login(email: String, password: String) async throws {
        let res: AuthResponse = try await APIClient.shared.post(
            "/auth/login",
            body: CredentialsBody(email: email, password: password),
            auth: false
        )
        TokenStore.save(access: res.accessToken, refresh: res.refreshToken)
        user = res.user
    }

    func register(name: String, email: String, password: String) async throws {
        let res: AuthResponse = try await APIClient.shared.post(
            "/auth/register",
            body: RegisterBody(name: name, email: email, password: password),
            auth: false
        )
        TokenStore.save(access: res.accessToken, refresh: res.refreshToken)
        user = res.user
    }

    func loginWithApple(identityToken: String, givenName: String?, familyName: String?) async throws {
        let name = (givenName != nil || familyName != nil)
            ? AppleName(givenName: givenName, familyName: familyName) : nil
        let res: AuthResponse = try await APIClient.shared.post(
            "/auth/apple",
            body: AppleSignInBody(identityToken: identityToken, fullName: name),
            auth: false
        )
        TokenStore.save(access: res.accessToken, refresh: res.refreshToken)
        user = res.user
    }

    // Permanently delete the account, server-side and on this device. App Store
    // Review Guideline 5.1.1(v) requires this to be reachable from inside the app
    // (Profile -> Delete Account), and to actually delete rather than deactivate.
    //
    // No password: the same guideline forbids requiring one to complete deletion,
    // which is what 1.0 (3) was rejected for. The typed DELETE confirmation in
    // DeleteAccountSheet is the guard, and the guideline allows exactly that.
    func deleteAccount() async throws {
        struct Deleted: Decodable { let deleted: Bool }
        let _: Deleted = try await APIClient.shared.delete("/me")
        purgeLocalData()
        TokenStore.clear()
        user = nil
    }

    // On-device state outlives the server row, and every local store is keyed by
    // user id — so without this the next account signed in on this device would
    // inherit the deleted student's mastery boxes, ✦ marks, and high scores.
    private func purgeLocalData() {
        WriteQueueManager.shared.purgeAll()
        LessonProgress.shared.purgeAll()
        DrillMastery.shared.purgeAll()
        let defaults = UserDefaults.standard
        for key in defaults.dictionaryRepresentation().keys where key.hasPrefix("rapidbest_") {
            defaults.removeObject(forKey: key)
        }
        // The Drills tab's recently-opened row goes too, as on Android (its drill store
        // is cleared whole): it was showing the deleted student's drills to the next one.
        defaults.removeObject(forKey: "drill_recents")
    }

    func logout() async {
        if let rt = TokenStore.refreshToken {
            struct OK: Codable { let ok: Bool? }
            let _: OK? = try? await APIClient.shared.post(
                "/auth/logout", body: ["refreshToken": rt], auth: false
            )
        }
        TokenStore.clear()
        user = nil
    }
}
