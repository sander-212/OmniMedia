import Foundation
import ObjectiveC.runtime
import SwiftUI
import Shared
#if canImport(GoogleSignIn)
import GoogleSignIn
#endif

@main
struct iOSApp: App {
    init() {
        MainViewControllerKt.initializeFirebaseIfNeeded()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .onOpenURL { url in
                    if Self.handleGoogleSignInURL(url) {
                        return
                    }
                    MainViewControllerKt.handleDeepLink(url: url.absoluteString)
                }
        }
    }

    private static func handleGoogleSignInURL(_ url: URL) -> Bool {
        #if canImport(GoogleSignIn)
        return GIDSignIn.sharedInstance.handle(url)
        #else
        guard let gidClass = NSClassFromString("GIDSignIn") as? NSObject.Type else {
            return false
        }
        let sharedSelector = NSSelectorFromString("sharedInstance")
        guard gidClass.responds(to: sharedSelector),
              let sharedInstance = gidClass.perform(sharedSelector)?.takeUnretainedValue() as? NSObject
        else {
            return false
        }
        let handleSelector = NSSelectorFromString("handleURL:")
        guard let method = class_getInstanceMethod(type(of: sharedInstance), handleSelector) else {
            return false
        }
        typealias HandleURLFunc = @convention(c) (AnyObject, Selector, NSURL) -> ObjCBool
        let imp = method_getImplementation(method)
        let function = unsafeBitCast(imp, to: HandleURLFunc.self)
        return function(sharedInstance, handleSelector, url as NSURL).boolValue
        #endif
    }
}
