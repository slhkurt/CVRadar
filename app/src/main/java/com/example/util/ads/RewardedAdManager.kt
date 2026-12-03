package com.example.util.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object RewardedAdManager {
    private const val TAG = "RewardedAdManager"
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Centralized AdMob configuration for CVRadar.
     *
     * YAYIN ÖNCESİ ÜRETİM TALİMATLARI (FINAL RELEASE):
     * 1) `REPLACE_WITH_YOUR_ID`: Aşağıdaki [PRODUCTION_ADMOB_APP_ID] alanını ve `res/values/strings.xml`
     *    içindeki `admob_app_id` değerini kendi CVRadar AdMob Uygulama Kimliğinizle değiştirin
     *    (örnek: "ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY").
     * 2) `REPLACE_WITH_YOUR_ID`: Aşağıdaki [PRODUCTION_REWARDED_AD_UNIT_ID] (veya ayrı kullanmak
     *    isterseniz PDF/Chat) alanlarını ve `res/values/strings.xml` içindeki `admob_rewarded_ad_unit_id`
     *    değerini kendi Ödüllü Reklam Birimi ID'nizle değiştirin (örnek: "ca-app-pub-XXXXXXXXXXXXXXXX/ZZZZZZZZZZ").
     * 3) Debug derlemelerinde politika ihlali olmaması için otomatik olarak Google resmi test ID'leri kullanılır.
     */
    object AdConfig {
        // Google Resmi Android Test Kimlikleri (Debug derlemelerinde otomatik kullanılır)
        const val TEST_ADMOB_APP_ID = "ca-app-pub-3940256099942544~3347511713"
        const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

        // REPLACE_WITH_YOUR_ID: Yayına çıkmadan önce kendi AdMob Uygulama Kimliğinizi (App ID) girin.
        // `res/values/strings.xml` -> `admob_app_id` değeriyle aynı olmalıdır.
        const val PRODUCTION_ADMOB_APP_ID = TEST_ADMOB_APP_ID // REPLACE_WITH_YOUR_ID

        // REPLACE_WITH_YOUR_ID: Yayına çıkmadan önce kendi Ödüllü Reklam Birimi ID'nizi (Rewarded Ad Unit ID) girin.
        const val PRODUCTION_REWARDED_AD_UNIT_ID = TEST_REWARDED_AD_UNIT_ID // REPLACE_WITH_YOUR_ID

        // İsteğe bağlı: PDF indirme ve AI Sohbet için farklı Ödüllü Reklam Birimleri kullanmak isterseniz
        // aşağıdaki alanlara kendi üretim ID'lerinizi girebilirsiniz (REPLACE_WITH_YOUR_ID).
        const val PRODUCTION_REWARDED_AD_UNIT_ID_PDF = PRODUCTION_REWARDED_AD_UNIT_ID // REPLACE_WITH_YOUR_ID
        const val PRODUCTION_REWARDED_AD_UNIT_ID_CHAT = PRODUCTION_REWARDED_AD_UNIT_ID // REPLACE_WITH_YOUR_ID

        // AI Kariyer Danışmanı & Ödüllü Reklam Hak Sabitleri
        const val FREE_AI_TRIAL_MESSAGES = 5
        const val REQUIRED_ADS_FOR_PDF = 1
        const val REQUIRED_ADS_FOR_CHAT = 2
        const val CHAT_UNLOCK_DURATION_MS = 1800000L // 30 dakika (30 * 60 * 1000 ms)
        const val CHAT_UNLOCK_DURATION_SECONDS = 1800L // 30 dakika (1800 saniye)

        fun resolvePdfAdUnitId(context: Context): String =
            resolveAdUnitId(context, PRODUCTION_REWARDED_AD_UNIT_ID_PDF)

        fun resolveChatAdUnitId(context: Context): String =
            resolveAdUnitId(context, PRODUCTION_REWARDED_AD_UNIT_ID_CHAT)

        private fun resolveAdUnitId(context: Context, configuredProdId: String): String {
            if (BuildConfig.DEBUG) {
                return TEST_REWARDED_AD_UNIT_ID
            }
            if (isValidAdUnitId(configuredProdId) && configuredProdId != TEST_REWARDED_AD_UNIT_ID) {
                return configuredProdId
            }
            val stringConfigured = runCatching {
                context.getString(R.string.admob_rewarded_ad_unit_id).trim()
            }.getOrDefault("")
            return if (isValidAdUnitId(stringConfigured)) {
                stringConfigured
            } else {
                TEST_REWARDED_AD_UNIT_ID
            }
        }

        private fun isValidAdUnitId(id: String): Boolean =
            id.startsWith("ca-app-pub-") && id.contains("/")
    }

    const val CHAT_UNLOCK_DURATION_MS = AdConfig.CHAT_UNLOCK_DURATION_MS
    const val REQUIRED_ADS_FOR_PDF = AdConfig.REQUIRED_ADS_FOR_PDF
    const val REQUIRED_ADS_FOR_CHAT = AdConfig.REQUIRED_ADS_FOR_CHAT

    private var cachedPdfAd: RewardedAd? = null
    private var cachedChatAd: RewardedAd? = null
    private var isInitialized = false
    private var isShowingAd = false

    private val _isAdLoading = MutableStateFlow(false)
    val isAdLoading: StateFlow<Boolean> = _isAdLoading.asStateFlow()

    fun initialize(context: Context) {
        if (isInitialized) return
        isInitialized = true
        val appContext = context.applicationContext
        initScope.launch {
            runCatching {
                MobileAds.initialize(appContext) {
                    initScope.launch(Dispatchers.Main) {
                        preloadAd(appContext)
                    }
                }
            }.onFailure {
                Log.w(TAG, "MobileAds initialization skipped or failed: ${it.message}")
            }
        }
    }

    fun preloadAd(context: Context) {
        val appContext = context.applicationContext
        preloadUnit(appContext, AdConfig.resolvePdfAdUnitId(appContext), isPdf = true)
        val chatUnitId = AdConfig.resolveChatAdUnitId(appContext)
        if (chatUnitId != AdConfig.resolvePdfAdUnitId(appContext)) {
            preloadUnit(appContext, chatUnitId, isPdf = false)
        }
    }

    private fun preloadUnit(appContext: Context, adUnitId: String, isPdf: Boolean) {
        val alreadyCached = if (isPdf) cachedPdfAd != null else cachedChatAd != null
        if (alreadyCached || _isAdLoading.value) return
        _isAdLoading.value = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            appContext,
            adUnitId,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (isPdf) {
                        cachedPdfAd = ad
                        if (AdConfig.resolveChatAdUnitId(appContext) == adUnitId && cachedChatAd == null) {
                            cachedChatAd = ad
                        }
                    } else {
                        cachedChatAd = ad
                    }
                    _isAdLoading.value = false
                    Log.d(TAG, "Rewarded ad preloaded successfully.")
                }

                override fun onAdFailedToLoad(loadError: LoadAdError) {
                    if (isPdf) cachedPdfAd = null else cachedChatAd = null
                    _isAdLoading.value = false
                    Log.w(TAG, "Rewarded ad failed to preload: ${loadError.message}")
                }
            }
        )
    }

    /**
     * Opens 1 RewardedAd directly without extra confirmation dialogs.
     * Triggers [onRewardEarnedAndClosed] ONLY after both `onUserEarnedReward` AND
     * `onAdDismissedFullScreenContent` fire.
     */
    fun showRewardedAdForPdf(
        activity: Activity,
        onRewardEarnedAndClosed: () -> Unit,
        onClosedWithoutReward: () -> Unit,
        onAdLoadFailed: (String) -> Unit
    ) {
        val adUnitId = AdConfig.resolvePdfAdUnitId(activity.applicationContext)
        val ready = cachedPdfAd
        cachedPdfAd = null
        if (cachedChatAd === ready) cachedChatAd = null
        showSingleRewardedAd(
            activity = activity,
            adUnitId = adUnitId,
            readyAd = ready,
            onRewardEarnedAndClosed = onRewardEarnedAndClosed,
            onClosedWithoutReward = onClosedWithoutReward,
            onAdLoadFailed = onAdLoadFailed
        )
    }

    /**
     * Opens 1 step of the 2-ad sequence (`1/2` -> `2/2`) for 30-minute (1,800,000ms) AI Career Advisor chat.
     */
    fun showRewardedAdForChatStep(
        activity: Activity,
        onRewardEarnedAndClosed: () -> Unit,
        onClosedWithoutReward: () -> Unit,
        onAdLoadFailed: (String) -> Unit
    ) {
        val adUnitId = AdConfig.resolveChatAdUnitId(activity.applicationContext)
        val ready = cachedChatAd ?: cachedPdfAd
        cachedChatAd = null
        if (cachedPdfAd === ready) cachedPdfAd = null
        showSingleRewardedAd(
            activity = activity,
            adUnitId = adUnitId,
            readyAd = ready,
            onRewardEarnedAndClosed = onRewardEarnedAndClosed,
            onClosedWithoutReward = onClosedWithoutReward,
            onAdLoadFailed = onAdLoadFailed
        )
    }

    private fun showSingleRewardedAd(
        activity: Activity,
        adUnitId: String,
        readyAd: RewardedAd?,
        onRewardEarnedAndClosed: () -> Unit,
        onClosedWithoutReward: () -> Unit,
        onAdLoadFailed: (String) -> Unit
    ) {
        if (isShowingAd) return

        if (readyAd != null) {
            presentAd(
                activity = activity,
                ad = readyAd,
                onRewardEarnedAndClosed = onRewardEarnedAndClosed,
                onClosedWithoutReward = onClosedWithoutReward,
                onShowFailed = onAdLoadFailed
            )
            return
        }

        _isAdLoading.value = true
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(
            activity,
            adUnitId,
            adRequest,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    _isAdLoading.value = false
                    presentAd(
                        activity = activity,
                        ad = ad,
                        onRewardEarnedAndClosed = onRewardEarnedAndClosed,
                        onClosedWithoutReward = onClosedWithoutReward,
                        onShowFailed = onAdLoadFailed
                    )
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    _isAdLoading.value = false
                    Log.e(TAG, "RewardedAd.load failed: ${error.message}")
                    onAdLoadFailed(
                        "Ödüllü reklam şu anda yüklenemedi (Kod: ${error.code}). Lütfen internet bağlantınızı kontrol edip tekrar deneyin."
                    )
                }
            }
        )
    }

    private fun presentAd(
        activity: Activity,
        ad: RewardedAd,
        onRewardEarnedAndClosed: () -> Unit,
        onClosedWithoutReward: () -> Unit,
        onShowFailed: (String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            onShowFailed("Reklam göstermek için aktif ekran bulunamadı. Lütfen tekrar deneyin.")
            return
        }

        isShowingAd = true
        var rewardEarned = false

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowingAd = false
                preloadAd(activity.applicationContext)
                if (rewardEarned) {
                    onRewardEarnedAndClosed()
                } else {
                    onClosedWithoutReward()
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                isShowingAd = false
                preloadAd(activity.applicationContext)
                Log.e(TAG, "Failed to show rewarded ad: ${adError.message}")
                onShowFailed("Ödüllü reklam gösterilemedi: ${adError.message}")
            }
        }

        ad.show(activity) { _ ->
            rewardEarned = true
            Log.d(TAG, "User earned reward from RewardedAd.")
        }
    }
}
