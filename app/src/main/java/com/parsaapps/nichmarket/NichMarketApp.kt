package com.parsaapps.nichmarket

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.parsaapps.nichmarket.billing.StoreBillingManager
import com.parsaapps.nichmarket.billing.createStoreBillingManager
import com.parsaapps.nichmarket.data.QuestionRepository
import com.parsaapps.nichmarket.data.UserStore
import com.parsaapps.nichmarket.auth.SecureSessionStore
import com.parsaapps.nichmarket.auth.SupabaseAuthRepository
import com.parsaapps.nichmarket.sync.SupabaseSyncRepository

/** وابستگی‌های سراسری اپ (بدون نیاز به DI فریم‌ورک) */
object Graph {
    lateinit var repository: QuestionRepository
        private set
    lateinit var userStore: UserStore
        private set
    lateinit var billing: StoreBillingManager
        private set
    lateinit var auth: SupabaseAuthRepository
        private set
    lateinit var sync: SupabaseSyncRepository
        private set

    fun init(app: Application, store: UserStore = UserStore(app), startBilling: Boolean = true) {
        repository = QuestionRepository(app)
        userStore = store
        billing = createStoreBillingManager(app, repository, userStore)
        auth = SupabaseAuthRepository(SecureSessionStore(app))
        sync = SupabaseSyncRepository(auth, userStore)
        if (startBilling) billing.start()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val downloaded = repository.refreshPublishedBanks()
            if (downloaded > 0) withContext(Dispatchers.Main) { billing.refreshPurchases() }
        }
    }
}

class NichMarketApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
    }
}
