import SwiftUI
import UIKit
import ComposeApp

/// Uygulama düzeyinde desteklenen yönler: oyun masasında (Kotlin: OrientationControl) yalnız yatay.
/// SwiftUI'de kök denetleyici UIHostingController olduğu için kilit burada uygulanmalıdır.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        OrientationControl.shared.landscapeLocked ? .landscape : .allButUpsideDown
    }
}

@main
struct iOSApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate

    var body: some Scene {
        WindowGroup {
            ComposeRootView()
                .ignoresSafeArea(.all)
                .background(Color(red: 0x07 / 255.0, green: 0x13 / 255.0, blue: 0x0E / 255.0))
        }
    }
}

/// Kök denetleyiciyi (yön kilidi + Compose ekranı) SwiftUI'ye taşır.
struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        RootViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

/// Compose ekranını alt denetleyici olarak taşır. Oyun masasında (Kotlin: OrientationControl)
/// ekranı yataya kilitler ve durum çubuğunu gizler.
final class RootViewController: UIViewController {
    private let compose: UIViewController = MainViewControllerKt.MainViewController()

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 0x07 / 255.0, green: 0x13 / 255.0, blue: 0x0E / 255.0, alpha: 1)
        addChild(compose)
        compose.view.frame = view.bounds
        compose.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(compose.view)
        compose.didMove(toParent: self)
        OrientationControl.shared.root = self
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        // Onay/izin pencereleri görünür bir denetleyiciden açılmalı.
        if AdMobRewarded.shared.root == nil { AdMobRewarded.shared.attach(root: self) }
    }

    override var supportedInterfaceOrientations: UIInterfaceOrientationMask {
        OrientationControl.shared.landscapeLocked ? .landscape : .allButUpsideDown
    }

    override var shouldAutorotate: Bool { true }

    override var prefersStatusBarHidden: Bool { OrientationControl.shared.statusBarHidden }

    override var preferredStatusBarStyle: UIStatusBarStyle { .lightContent }

    override var prefersHomeIndicatorAutoHidden: Bool { OrientationControl.shared.statusBarHidden }
}
