import SwiftUI
import Shared

// The whole UI is VMote's shared Compose code (MainViewController.kt); this only hosts it.
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { MainViewControllerKt.MainViewController() }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}

@main
struct VMoteApp: App {
    var body: some SwiftUI.Scene {
        WindowGroup {
            // Edge to edge, like the Android app: the shared screens keep clear of the notch and
            // home indicator themselves.
            ComposeView().ignoresSafeArea()
        }
    }
}
