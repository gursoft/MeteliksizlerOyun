import UIKit
import AppTrackingTransparency
import GoogleMobileAds
import UserMessagingPlatform
import ComposeApp

/// iOS: Google Mobile Ads SDK ile ödüllü reklam. Kotlin'deki RewardedAdPresenter arayüzünü uygular.
/// Coin'i uygulama yüklemez; Google reklam bitince sunucuya imzalı bildirim (SSV) gönderir.
final class AdMobRewarded: NSObject, RewardedAdPresenter, FullScreenContentDelegate {
    static let shared = AdMobRewarded()

    weak var root: UIViewController?
    private var started = false
    private var consentChecked = false
    private var current: RewardedAd?
    private var earned = false
    private var finish: ((Bool, String?) -> Void)?

    /// Uygulama açılınca: AB onay penceresi (UMP), ardından iOS takip izni (ATT), sonra SDK başlatma.
    func attach(root: UIViewController) {
        self.root = root
        RewardedAds.shared.presenter = self
        ConsentInformation.shared.requestConsentInfoUpdate(with: RequestParameters()) { [weak self] _ in
            guard let self else { return }
            DispatchQueue.main.async {
                ConsentForm.loadAndPresentIfRequired(from: self.root) { [weak self] _ in
                    self?.consentChecked = true
                    self?.startIfAllowed()
                }
            }
        }
    }

    private func startIfAllowed() {
        guard !started, ConsentInformation.shared.canRequestAds else { return }
        started = true
        if #available(iOS 14, *) {
            ATTrackingManager.requestTrackingAuthorization { _ in
                DispatchQueue.main.async { MobileAds.shared.start(completionHandler: nil) }
            }
        } else {
            MobileAds.shared.start(completionHandler: nil)
        }
    }

    func show(adUnitId: String, userId: String, customData: String, onDone: @escaping (KotlinBoolean, String?) -> Void) {
        DispatchQueue.main.async {
            let complete: (Bool, String?) -> Void = { rewarded, error in
                onDone(KotlinBoolean(bool: rewarded), error)
            }
            guard ConsentInformation.shared.canRequestAds else {
                complete(false, "Reklam izni verilmedi.")
                return
            }
            self.startIfAllowed()
            guard self.finish == nil else {
                complete(false, "Bir reklam zaten gösteriliyor.")
                return
            }
            self.finish = complete
            self.earned = false
            RewardedAd.load(with: adUnitId, request: Request()) { [weak self] ad, error in
                guard let self else { return }
                guard let ad, error == nil else {
                    self.done(false, "Şu an gösterilecek reklam yok. Biraz sonra tekrar deneyin.")
                    return
                }
                let options = ServerSideVerificationOptions()
                options.userIdentifier = userId
                options.customRewardText = customData
                ad.serverSideVerificationOptions = options
                ad.fullScreenContentDelegate = self
                self.current = ad
                guard let presenter = self.topController() else {
                    self.done(false, "Reklam gösterilemedi.")
                    return
                }
                ad.present(from: presenter) { [weak self] in self?.earned = true }
            }
        }
    }

    private func topController() -> UIViewController? {
        var top = root
        while let presented = top?.presentedViewController { top = presented }
        return top
    }

    private func done(_ rewarded: Bool, _ error: String?) {
        let callback = finish
        finish = nil
        current = nil
        callback?(rewarded, error)
    }

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        done(earned, nil)
    }

    func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        done(false, "Reklam gösterilemedi.")
    }
}
