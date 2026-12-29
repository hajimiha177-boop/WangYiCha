package com.wangyicha.ipcheck.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wangyicha.ipcheck.MainViewModel
import com.wangyicha.ipcheck.ui.screens.DetectScreen
import com.wangyicha.ipcheck.ui.screens.LookupScreen
import com.wangyicha.ipcheck.ui.screens.RelayScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WangYiChaRoot(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.snackbar) {
        state.snackbar?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("网易查", text))
        viewModel.showMessage("已复制到剪贴板")
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Outlined.Public, contentDescription = "检测") },
                    label = { Text("检测") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Outlined.TravelExplore, contentDescription = "中转") },
                    label = { Text("中转") },
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Outlined.Search, contentDescription = "查询") },
                    label = { Text("查询") },
                )
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.padding(padding),
        ) {
            when (tab) {
                0 -> DetectScreen(
                    state = state,
                    onRefresh = { viewModel.refresh() },
                    onCopy = ::copy,
                    onCopyReport = { copy(viewModel.buildReportText()) },
                )
                1 -> RelayScreen(
                    state = state,
                    onRefresh = { viewModel.refresh() },
                    onTargetChange = viewModel::updateTracerouteTarget,
                    onTrace = viewModel::runTraceroute,
                )
                else -> LookupScreen(
                    state = state,
                    onQueryChange = viewModel::updateLookupQuery,
                    onLookup = viewModel::lookup,
                    onCopy = ::copy,
                )
            }
        }
    }
}
