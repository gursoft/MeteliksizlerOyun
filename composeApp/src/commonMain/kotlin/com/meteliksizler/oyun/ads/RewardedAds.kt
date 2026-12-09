package com.meteliksizler.oyun.ads

/**
 * Ödüllü reklamı gösteren platform kodu (Android: Google Mobile Ads SDK,
 * iOS: Swift tarafında GoogleMobileAds). Uygulama açılırken [RewardedAds.presenter]'a atanır.
 *
 * Coin'i uygulama yüklemez: reklam tamamlanınca Google sunucumuza imzalı bildirim (SSV) gönderir.
 * [userId] ve [customData] bu bildirimde geri gelir; customData tek kullanımlık jetondur.
 */
interface RewardedAdPresenter {
    /**
     * Reklamı yükleyip gösterir. Bitince [onDone] ana iş parçacığında bir kez çağrılır:
     * rewarded = kullanıcı ödülü hak etti; error = gösterilemediyse kullanıcıya gösterilecek metin.
     */
    fun show(adUnitId: String, userId: String, customData: String, onDone: (rewarded: Boolean, error: String?) -> Unit)
}

object RewardedAds {
    var presenter: RewardedAdPresenter? = null
}
