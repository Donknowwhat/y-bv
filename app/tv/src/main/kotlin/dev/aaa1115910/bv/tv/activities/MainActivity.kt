package dev.aaa1115910.bv.tv.activities

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import dev.aaa1115910.bv.R
import dev.aaa1115910.bv.tv.BVApplication
import dev.aaa1115910.bv.tv.screens.MainScreen
import dev.aaa1115910.bv.tv.screens.RegionBlockScreen
import dev.aaa1115910.bv.tv.screens.user.lock.UnlockUserScreen
import dev.aaa1115910.bv.tv.ui.theme.BVTheme
import dev.aaa1115910.bv.util.NetworkUtil
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val userRepository: UserRepository by inject()
    private val logger = KotlinLogging.logger {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val context = LocalContext.current
            val prefs = remember {
                context.getSharedPreferences("bv_region_prefs", Context.MODE_PRIVATE)
            }

            val scope = rememberCoroutineScope()
            var isCheckingNetwork by remember { mutableStateOf(true) }
            var isCheckingUserLock by remember { mutableStateOf(true) }
            val isChecking by remember {
                derivedStateOf { isCheckingNetwork || isCheckingUserLock }
            }
            var isMainlandChina by remember { mutableStateOf(false) }
            var userLockLocked by remember { mutableStateOf(false) }

            // 本地标记：是否已经豁免过地区限制
            var hasBypassed by remember {
                mutableStateOf(prefs.getBoolean("region_bypassed", false))
            }

            // 检查用户锁
            LaunchedEffect(Unit) {
                val uid = userRepository.uid
                userLockLocked = userRepository.findUserByUid(uid)?.lock ?: false
                logger.info("默认用户：${userRepository.username}")
                isCheckingUserLock = false
            }

            // 检测是否在中国大陆
            LaunchedEffect(Unit) {
                scope.launch(Dispatchers.Default) {
                    isMainlandChina = NetworkUtil.isMainlandChina()
                    isCheckingNetwork = false
                }
            }

            // 如果在大陆且未豁免，30秒后自动豁免并进入主界面
            LaunchedEffect(isMainlandChina, hasBypassed) {
                if (isMainlandChina && !hasBypassed) {
                    delay(30_000L)
                    prefs.edit().putBoolean("region_bypassed", true).apply()
                    hasBypassed = true
                    isMainlandChina = false
                }
            }

            BVTheme {
                when {
                    isChecking -> {
                        // 检查中，可保持空白或原有启动页
                    }
                    isMainlandChina && !hasBypassed -> {
                        RegionBlockScreen()
                    }
                    else -> {
                        if (!userLockLocked) {
                            MainScreen()
                        } else {
                            UnlockUserScreen(
                                onUnlockSuccess = { user ->
                                    logger.info("为用户解锁用户锁${user.uid}")
                                    userLockLocked = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
