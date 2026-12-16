package moe.shizuku.manager.management

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.activity.ComponentActivity
import androidx.annotation.MainThread
import androidx.compose.runtime.Immutable
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import moe.shizuku.manager.authorization.AuthorizationManager
import moe.shizuku.manager.utils.ShizukuSystemApis
import moe.shizuku.manager.utils.UserHandleCompat
import rikka.lifecycle.Resource
import rikka.lifecycle.activitySharedViewModels
import rikka.lifecycle.sharedViewModels

@Immutable
data class AppEntry(
    val packageName: String,
    val uid: Int,
    val label: String,
    val requiresRoot: Boolean,
    val granted: Boolean,
    val applicationInfo: ApplicationInfo,
)

@MainThread
fun ComponentActivity.appsViewModel() = sharedViewModels { AppsViewModel(this) }

@MainThread
fun Fragment.appsViewModel() = activitySharedViewModels { AppsViewModel(requireContext()) }

class AppsViewModel(context: Context) : ViewModel() {

    private val appContext = context.applicationContext
    private val _packages = MutableLiveData<Resource<List<AppEntry>>>()
    val packages = _packages as LiveData<Resource<List<AppEntry>>>

    private val _grantedCount = MutableLiveData<Resource<Int>>()
    val grantedCount = _grantedCount as LiveData<Resource<Int>>

    fun load(onlyCount: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val pm = appContext.packageManager
                val myUserId = UserHandleCompat.myUserId()
                val list = ArrayList<AppEntry>()
                var count = 0
                for (pi in AuthorizationManager.getPackages()) {
                    val ai = pi.applicationInfo ?: continue
                    val uid = ai.uid
                    val granted = AuthorizationManager.granted(pi.packageName, uid)
                    if (granted) count++
                    if (onlyCount) continue
                    val userId = UserHandleCompat.getUserId(uid)
                    val label = if (userId != myUserId) {
                        val userInfo = runCatching { ShizukuSystemApis.getUserInfo(userId) }.getOrNull()
                        "${ai.loadLabel(pm)} - ${userInfo?.name} ($userId)"
                    } else {
                        ai.loadLabel(pm).toString()
                    }
                    val requiresRoot = ai.metaData?.getBoolean("moe.shizuku.client.V3_REQUIRES_ROOT") == true
                    list.add(AppEntry(pi.packageName, uid, label, requiresRoot, granted, ai))
                }
                if (!onlyCount) _packages.postValue(Resource.success(list))
                _grantedCount.postValue(Resource.success(count))
            } catch (_: CancellationException) {

            } catch (e: Throwable) {
                _packages.postValue(Resource.error(e, null))
                _grantedCount.postValue(Resource.error(e, 0))
            }
        }
    }
}
