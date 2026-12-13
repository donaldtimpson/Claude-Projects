import Foundation
import Security

// Access + refresh tokens live in the iOS Keychain (never UserDefaults).
enum TokenStore {
    private static let service = "com.timpsonlyceum.Lyceum"
    private static let accessKey = "accessToken"
    private static let refreshKey = "refreshToken"
    private static let userKey = "sessionUser"
    private static let placeholderKey = "handlePlaceholder"

    static var accessToken: String? { read(accessKey) }
    static var refreshToken: String? { read(refreshKey) }

    static func save(access: String, refresh: String) {
        write(accessKey, access)
        write(refreshKey, refresh)
    }

    static func clear() {
        delete(accessKey)
        delete(refreshKey)
        delete(userKey)
        delete(placeholderKey)
    }

    // The handle the server assigned (shown until the student picks one), kept with
    // the user it belongs to so Progress still says who you are with no connection.
    static func handlePlaceholder(for userId: String) -> String? {
        guard let stored = read(placeholderKey) else { return nil }
        let parts = stored.split(separator: "|", maxSplits: 1).map(String.init)
        return parts.count == 2 && parts[0] == userId ? parts[1] : nil
    }

    static func saveHandlePlaceholder(_ handle: String, for userId: String) {
        write(placeholderKey, "\(userId)|\(handle)")
    }

    // The last user /me (or sign-in) confirmed for these tokens. Opening the app with
    // no connection can't ask /me, and treating that as "signed out" hid Review and
    // Mark as watched (and their offline queue) from a student who never signed out.
    static var user: AuthUser? {
        get { read(userKey).flatMap { try? JSONDecoder().decode(AuthUser.self, from: Data($0.utf8)) } }
        set {
            guard let newValue, let data = try? JSONEncoder().encode(newValue),
                  let text = String(data: data, encoding: .utf8) else { return }
            write(userKey, text)
        }
    }

    private static func baseQuery(_ key: String) -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key,
        ]
    }

    private static func write(_ key: String, _ value: String) {
        delete(key)
        var attrs = baseQuery(key)
        attrs[kSecValueData as String] = Data(value.utf8)
        attrs[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlock
        SecItemAdd(attrs as CFDictionary, nil)
    }

    private static func read(_ key: String) -> String? {
        var query = baseQuery(key)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        guard SecItemCopyMatching(query as CFDictionary, &item) == errSecSuccess,
              let data = item as? Data,
              let str = String(data: data, encoding: .utf8)
        else { return nil }
        return str
    }

    private static func delete(_ key: String) {
        SecItemDelete(baseQuery(key) as CFDictionary)
    }
}
