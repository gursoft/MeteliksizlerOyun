import SwiftUI
import UIKit
import ComposeApp

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeRootView()
                .ignoresSafeArea(.all)
                .background(Color(red: 0x07 / 255.0, green: 0x13 / 255.0, blue: 0x0E / 255.0))
        }
    }
}

/// Kotlin tarafındaki kök denetleyiciyi (yön kilidi + Compose ekranı) SwiftUI'ye taşır.
struct ComposeRootView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
