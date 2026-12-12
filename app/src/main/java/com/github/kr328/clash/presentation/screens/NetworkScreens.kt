package com.github.kr328.clash.presentation.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.kr328.clash.core.model.*
import com.github.kr328.clash.presentation.FeatureViewModel
import com.github.kr328.clash.remote.Broadcasts
import com.github.kr328.clash.remote.Remote
import java.util.UUID
import com.github.kr328.clash.service.settings.UiPreferences
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

internal fun latencyLabel(delay: Int, failed: String, untested: String): String = when {
    delay < 0 -> failed
    delay == 0 || delay >= 0xffff -> untested
    else -> "$delay ms"
}

@Composable
private fun LatencyBadge(delay: Int) {
    val tint = proxyLatencyColor(delay)
    Text(latencyLabel(delay, text("Failed","失败"), text("Not tested","未测试")),
        Modifier.background(tint.copy(alpha = .10f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable private fun proxyLatencyColor(delay: Int): Color {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    return when {
        delay < 0 -> colors.error
        delay == 0 || delay >= 0xffff -> colors.onSurfaceVariant
        delay <= 200 -> if (dark) Color(0xFF81C784) else Color(0xFF2E7D32)
        delay <= 500 -> if (dark) Color(0xFFFFD54F) else Color(0xFF915900)
        else -> colors.error
    }
}

@Composable private fun localizedGroupName(name: String): String = when (name.lowercase()) {
    "selector" -> text("Selector", "选择器")
    "urltest", "url-test", "url test" -> text("URL test", "自动测速")
    "fallback" -> text("Fallback", "故障转移")
    "loadbalance", "load-balance", "load balance" -> text("Load balance", "负载均衡")
    "relay" -> text("Relay", "中继")
    "global" -> text("Global", "全局")
    "direct" -> text("Direct", "直连")
    "reject" -> text("Reject", "拒绝")
    "pass" -> text("Pass", "直连")
    "compatible" -> text("Compatible", "兼容")
    else -> name
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun ProxyScreen(prefs:UiPreferences,query:String,onPrefs:((UiPreferences)->UiPreferences)->Unit,model:FeatureViewModel=viewModel()) {
    val groups by model.groups.collectAsStateWithLifecycle();val group by model.group.collectAsStateWithLifecycle();val busy by model.busy.collectAsStateWithLifecycle();val error by model.error.collectAsStateWithLifecycle()
    var selected by rememberSaveable{mutableStateOf(prefs.proxyLastGroup)}
    var loadedRevision by remember { mutableIntStateOf(0) }
    val sort=runCatching{ProxySort.valueOf(prefs.proxySort)}.getOrDefault(ProxySort.Default)
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val observer = object : Broadcasts.Observer {
            override fun onServiceRecreated() { revision++ }
            override fun onStarted() { revision++ }
            override fun onStopped(cause: String?) { revision++ }
            override fun onProfileChanged() { revision++ }
            override fun onProfileLoaded() { revision++ }
            override fun onProfileUpdateCompleted(uuid: UUID?) { revision++ }
            override fun onProfileUpdateFailed(uuid: UUID?, reason: String?) = Unit
        }
        Remote.broadcasts.addObserver(observer)
        onDispose { Remote.broadcasts.removeObserver(observer) }
    }
    LaunchedEffect(prefs.proxyExcludeNotSelectable, revision) {
        kotlinx.coroutines.delay(80)
        model.loadGroups(prefs.proxyExcludeNotSelectable).join()
        val next = selected.takeIf { it in model.groups.value } ?: model.groups.value.firstOrNull().orEmpty()
        selected = next
        loadedRevision++
    }
    LaunchedEffect(selected, sort, loadedRevision) {
        if (loadedRevision == 0) return@LaunchedEffect
        if (selected.isNotBlank()) {
            model.loadGroup(selected, sort)
        } else {
            model.group.value = null
        }
    }
    LaunchedEffect(selected) {
        if (selected.isNotBlank() && selected != prefs.proxyLastGroup) onPrefs { it.copy(proxyLastGroup = selected) }
    }
    Column(Modifier.fillMaxSize()) {
        if(groups.isNotEmpty()) {
            val selectedIndex=groups.indexOf(selected).coerceAtLeast(0)
            if(groups.size<=4) {
                SecondaryTabRow(selectedTabIndex=selectedIndex,containerColor=Color.Transparent,contentColor=MaterialTheme.colorScheme.primary) {
                    groups.forEach{g->Tab(selected=g==selected,onClick={selected=g},text={Text(localizedGroupName(g))})}
                }
            } else {
                SecondaryScrollableTabRow(selectedTabIndex=selectedIndex,containerColor=Color.Transparent,contentColor=MaterialTheme.colorScheme.primary,edgePadding=16.dp) {
                    groups.forEach{g->Tab(selected=g==selected,onClick={selected=g},text={Text(localizedGroupName(g))})}
                }
            }
        }
        if(error!=null)ErrorState(error!!){revision++}
        if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
            Icon(Icons.Default.AccountTree,null,Modifier.size(16.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(localizedGroupName(group?.type.orEmpty()),Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
            TextButton(enabled=selected.isNotBlank()&&!busy,onClick={model.action{model.repository.healthCheck(selected);model.group.value=model.repository.group(selected,sort)}}){Icon(Icons.Default.Speed,null);Text(text("Test latency","测速"))}
        }
        val nodes = remember(group, query) {
            val proxies = group?.proxies.orEmpty()
            if (query.isBlank()) proxies else proxies.filter { it.name.contains(query,true) || it.title.contains(query,true) }
        }
        if(nodes.isEmpty()&&!busy && error == null) EmptyState(
            if (query.isNotBlank()) text("No matching nodes","没有匹配的节点")
            else text("Connect with a subscription and use Rule or Global mode to see nodes.","连接订阅后，切换到规则或全局模式查看节点。")
        )
        if (prefs.proxyViewMode == "List") {
            LazyColumn(contentPadding=PaddingValues(16.dp,4.dp,16.dp,16.dp + LocalDockPadding.current)) {
                itemsIndexed(nodes,key={_,node->node.name}){index,node->
                    ProxyListRow(
                        node=node,
                        active=node.name==group?.now,
                        showFlag=prefs.proxyIconStyle=="Flag",
                        onClick={
                            if(node.isGroup&&node.name in groups)selected=node.name
                            else model.action{
                                check(model.repository.select(selected,node.name)){"This group does not allow manual selection"}
                                model.group.value=model.repository.group(selected,sort)
                            }
                        },
                    )
                    if (index < nodes.lastIndex) HorizontalDivider(color=MaterialTheme.colorScheme.outlineVariant.copy(alpha=0.35f))
                }
            }
        } else {
            val columns = prefs.proxyLine.coerceIn(1,4)
            val windowWidth = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
            val showProtocol = with(androidx.compose.ui.platform.LocalDensity.current) {
                (windowWidth.toDp() - 28.dp) / columns >= 150.dp
            }
            LazyVerticalGrid(columns=GridCells.Fixed(columns),contentPadding=PaddingValues(14.dp,4.dp,14.dp,16.dp + LocalDockPadding.current),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(nodes,key={it.name}){node->
                    ProxyGridCard(
                        node=node,
                        active=node.name==group?.now,
                        density=prefs.proxyDensity,
                        showProtocol=showProtocol,
                        showFlag=prefs.proxyIconStyle=="Flag",
                        onClick={
                            if(node.isGroup&&node.name in groups)selected=node.name
                            else model.action{
                                check(model.repository.select(selected,node.name)){"This group does not allow manual selection"}
                                model.group.value=model.repository.group(selected,sort)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable private fun ProxyGridCard(node:Proxy,active:Boolean,density:String,showProtocol:Boolean,showFlag:Boolean,onClick:()->Unit) {
    val c = MaterialTheme.colorScheme
    val compact = density == "Tight" || density == "Compact"
    val inset = when { compact -> 9.dp; density == "Loose" -> 16.dp; else -> 12.dp }
    val flag = if (showFlag) leadingNodeFlag(node.name) else ""
    val title = node.title.ifBlank { node.name }.let {
        if (flag.isBlank()) it else it.removePrefix(flag).trimStart().ifBlank { it }
    }
    Surface(
        onClick = onClick, selected = active, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = if (active) c.primaryContainer.copy(alpha = .88f) else glassTint(),
        border = if (active) BorderStroke(1.5.dp, c.primary) else glassEdge()
    ) {
        Column(Modifier.padding(inset), verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (flag.isEmpty()) title else "$flag $title", Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    minLines = if (compact) 1 else 2, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                if (active) Icon(Icons.Default.CheckCircle, null, Modifier.size(17.dp), tint = c.primary)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (showProtocol) {
                    Text(node.subtitle.ifBlank { node.type }, Modifier.weight(1f).padding(end = 4.dp),
                        style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                LatencyBadge(node.delay)
            }
        }
    }
}

@Composable private fun ProxyListRow(node:Proxy,active:Boolean,showFlag:Boolean,onClick:()->Unit) {
    Surface(selected = active, onClick = onClick, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if(active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=12.dp),
            verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(12.dp),
        ) {
            if(showFlag) { val flag=leadingNodeFlag(node.name); if(flag.isNotEmpty()) Text(flag) }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                Text(
                    node.title.ifBlank{node.name},
                    style=MaterialTheme.typography.titleSmall,
                    fontWeight=if(active)FontWeight.Bold else FontWeight.Normal,
                    maxLines=1,
                    overflow=TextOverflow.Ellipsis,
                )
                Text(node.subtitle.ifBlank{node.type},style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            LatencyBadge(node.delay)
            if(active)Icon(Icons.Default.Check,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable fun ProvidersScreen(model:FeatureViewModel=viewModel()) {
    val providers by model.providers.collectAsStateWithLifecycle();val busy by model.busy.collectAsStateWithLifecycle();val error by model.error.collectAsStateWithLifecycle()
    LaunchedEffect(Unit){model.loadProviders()}
    LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Text(text("Proxy sources supply nodes. Rule sources decide which traffic uses them. Refresh these lists independently of the subscription.",
                "代理源提供节点，规则源决定哪些流量走代理。可以单独刷新这些列表，无需更新整个订阅。"),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val remote = providers.filter { it.vehicleType == Provider.VehicleType.HTTP }
        if (remote.isNotEmpty()) item {
            TextButton(enabled = !busy, onClick = { model.action {
                remote.forEach { model.repository.updateProvider(it) }
                model.providers.value = model.repository.providers()
            } }) {
                Icon(Icons.Default.Refresh, null)
                Text(text("Refresh remote sources","刷新远程源") + " (${remote.size})")
            }
        }
        if(busy)item{LinearProgressIndicator(Modifier.fillMaxWidth())};if(error!=null)item{ErrorState(error!!){model.loadProviders()}}
        if(providers.isEmpty()&&!busy)item{EmptyState(text("No providers in the active configuration","当前配置没有独立的代理源或规则源"))}
        items(providers,key={"${it.type}/${it.name}"}){p->InfoCard(p.name,"${if(p.type == Provider.Type.Proxy) text("Proxy","代理源") else text("Rule","规则源")} · ${p.vehicleType}\n${text("Updated","更新于")} ${DateFormat.getDateTimeInstance().format(Date(p.updatedAt))}",icon=Icons.Default.Cloud,trailing={if(p.vehicleType == Provider.VehicleType.HTTP) IconButton(enabled=!busy,onClick={model.action{model.repository.updateProvider(p);model.providers.value=model.repository.providers()}}){Icon(Icons.Default.Refresh,text("Update","更新"))}})}
    }
}

@Composable fun ConnectionsScreen(prefs:UiPreferences,onPrefs:((UiPreferences)->UiPreferences)->Unit,query:String,onQueryChange:(String)->Unit,model:FeatureViewModel=viewModel()) {
    val list by model.connections.collectAsStateWithLifecycle();val error by model.error.collectAsStateWithLifecycle();var selected by remember{mutableStateOf<ConnectionItem?>(null)};var confirmAll by remember{mutableStateOf(false)};var paused by rememberSaveable{mutableStateOf(false)}
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(paused, prefs.lightweightMode, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (!paused) { model.loadConnections().join(); delay(if (prefs.lightweightMode) 5_000 else 1_500) }
        }
    }
    val rows = remember(list, query, prefs.connectionsSort, prefs.connectionsSortReversed) {
        val filtered = if (query.isBlank()) list else list.filter {
            it.host.contains(query,true) || it.destination.contains(query,true) ||
                it.process.orEmpty().contains(query,true) || it.rule.orEmpty().contains(query,true) ||
                it.chains.orEmpty().contains(query,true)
        }
        val sorted = when(prefs.connectionsSort) {
            "Time" -> filtered.sortedByDescending { it.start }
            "Name" -> filtered.sortedBy { it.host }
            else -> filtered.sortedByDescending { it.upload + it.download }
        }
        if (prefs.connectionsSortReversed) sorted.asReversed() else sorted
    }
    LazyColumn(contentPadding=PaddingValues(horizontal=16.dp, vertical=6.dp)) {
        item { Text(text("Active connections","活动连接") + " · ${rows.size}",
            style=MaterialTheme.typography.titleMedium, modifier=Modifier.padding(vertical=6.dp)) }
        item{Row(Modifier.horizontalScroll(rememberScrollState())){FilterChip(paused,{paused=!paused},label={Text(text("Pause","暂停"))});Spacer(Modifier.width(8.dp));FilterChip(prefs.connectionsGroupByProcess,{onPrefs{it.copy(connectionsGroupByProcess=!it.connectionsGroupByProcess)}},label={Text(text("Group","分组"))});TextButton(onClick={onPrefs{it.copy(connectionsSort=when(it.connectionsSort){"Size"->"Time";"Time"->"Name";else->"Size"})}}){Text(when(prefs.connectionsSort){"Time"->text("Time","时间");"Name"->text("Name","名称");else->text("Size","大小")});Icon(if(prefs.connectionsSortReversed)Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,null)};IconButton(onClick={onPrefs{it.copy(connectionsSortReversed=!it.connectionsSortReversed)}}){Icon(Icons.Default.Sort,null)}}}
        item{TextButton(onClick={confirmAll=true},enabled=list.isNotEmpty()){Icon(Icons.Default.Close,null);Text("${text("Close all connections","关闭所有连接")} (${list.size})")}}
        if(error!=null)item{ErrorState(error!!){model.loadConnections()}}
        if(rows.isEmpty())item{EmptyState(text("No matching connections","没有匹配的连接"))}
        if(prefs.connectionsGroupByProcess)rows.groupBy{it.process?.ifBlank{null}?:"Unknown"}.forEach{(process,entries)->
            item(key="group/$process") {
                val collapsed = process in prefs.connectionsCollapsedGroups
                Row(Modifier.fillMaxWidth().clickable {
                    onPrefs { it.copy(connectionsCollapsedGroups = if (collapsed)
                        it.connectionsCollapsedGroups - process else it.connectionsCollapsedGroups + process) }
                }.padding(vertical=12.dp), verticalAlignment=Alignment.CenterVertically) {
                    Text(if (process == "Unknown") text("Unknown process","未知进程") else process,
                        Modifier.weight(1f), style=MaterialTheme.typography.titleSmall, maxLines=1, overflow=TextOverflow.Ellipsis)
                    Text(entries.size.toString(), style=MaterialTheme.typography.labelMedium)
                    Icon(if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess, null)
                }
            }
            if(process !in prefs.connectionsCollapsedGroups)items(entries,key={it.id}){c->ConnectionRow(c){selected=c}}
        }else items(rows,key={it.id}){c->ConnectionRow(c){selected=c}}
    }
    selected?.let{c->AlertDialog(onDismissRequest={selected=null},title={Text(c.host.ifBlank{c.destination})},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){listOf("ID" to c.id,"Protocol" to "${c.network} / ${c.type}","Source" to c.source,"Destination" to c.destination,"Process" to c.process,"Rule" to c.rule,"Chain" to c.chains).forEach{(label,value)->Text("$label: ${value.orEmpty()}")}}},confirmButton={TextButton(onClick={selected=null;model.action{model.repository.closeConnection(c.id);model.connections.value=model.repository.connections()}}){Text(text("Close connection","关闭连接"))}},dismissButton={TextButton(onClick={selected=null}){Text(text("Back","返回"))}})}
    if(confirmAll)ConfirmDialog(text("Close all connections?","关闭所有连接？"),text("Applications may reconnect automatically.","应用可能会自动重新连接。"),{confirmAll=false}){confirmAll=false;model.action{list.forEach{model.repository.closeConnection(it.id)};model.connections.value=model.repository.connections()}}
}
@Composable
private fun ConnectionRow(c:ConnectionItem,onClick:()->Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(vertical=11.dp),
        verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(c.host.ifBlank { c.destination }, style=MaterialTheme.typography.titleSmall,
                maxLines=1, overflow=TextOverflow.Ellipsis)
            val process = c.process.orEmpty().ifBlank { text("Unknown process","未知进程") }
            Text("${c.network.uppercase()} · $process", style=MaterialTheme.typography.bodySmall,
                color=colors.onSurfaceVariant, maxLines=1, overflow=TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment=Alignment.End, verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text("↓ ${bytes(c.download)}", color=colors.primary, style=MaterialTheme.typography.labelMedium)
            Text("↑ ${bytes(c.upload)}", color=colors.onSurfaceVariant, style=MaterialTheme.typography.labelMedium)
        }
        Icon(Icons.Default.ChevronRight, null, Modifier.size(16.dp), tint=colors.onSurfaceVariant)
    }
    HorizontalDivider(color=colors.outlineVariant.copy(alpha=.5f))
}

@Composable fun QualityScreen(model:FeatureViewModel=viewModel()) {
    val quality by model.quality.collectAsStateWithLifecycle()
    val exit by model.ip.collectAsStateWithLifecycle()
    val direct by model.directIp.collectAsStateWithLifecycle()
    val busy by model.busy.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var address by rememberSaveable { mutableStateOf("") }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val q = quality
    val tabs = listOf(
        text("Overview", "概览"),
        text("Risk", "风险"),
        text("Network", "网络"),
        text("Sources", "来源"),
    )
    LaunchedEffect(Unit) { model.loadQuality() }
    Column(Modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            tabs.forEachIndexed { index, label ->
                Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(label) })
            }
        }
        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OutlinedTextField(
                    address,
                    { address = it },
                    Modifier.fillMaxWidth(),
                    label = { Text(text("IP address (blank uses exit IP)", "IP 地址（留空使用出口 IP）")) },
                )
            }
            item { Button(enabled = !busy, onClick = { model.loadQuality(address) }) { Text(text("Check quality", "检测质量")) } }
            if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error != null) item { ErrorState(error!!) { model.loadQuality(address) } }
            when (selectedTab) {
                0 -> {
                    item { QualityIpCard(text("Proxy exit", "代理出口"), exit, Icons.Default.Public) }
                    item { QualityIpCard(text("Direct network", "直连网络"), direct, Icons.Default.Dns) }
                    if (q != null) {
                        calculateIpQualityScore(q)?.let { score ->
                            item { QualityScoreCard(score) }
                        }
                        val countries = q.sources.mapNotNull { it.country }.filter { it.isNotBlank() }.distinct()
                        if (countries.isNotEmpty()) {
                            item {
                                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(text("Country consensus", "国家共识"), style = MaterialTheme.typography.titleMedium)
                                        QualityDetailRow(text("Countries", "国家"), countries.joinToString(" · "))
                                    }
                                }
                            }
                        }
                        item { SectionTitle(text("Risk overview", "风险概览")) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                RiskGaugeCard(
                                    title = "Scamalytics",
                                    value = q.scamalyticsScore ?: "—",
                                    caption = q.scamalyticsRisk,
                                    progress = riskPercent(q.scamalyticsScore, 100f),
                                    icon = Icons.Default.Security,
                                    modifier = Modifier.weight(1f),
                                )
                                RiskGaugeCard(
                                    title = "ProxyCheck",
                                    value = formatRiskPercent(q.proxyCheckRisk, 100f),
                                    caption = listOfNotNull(q.proxyCheckProxy, q.proxyCheckType).joinToString(" · ").takeIf { it.isNotBlank() },
                                    progress = riskPercent(q.proxyCheckRisk, 100f),
                                    icon = Icons.Default.Shield,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else if (!busy) {
                        item { EmptyState(text("No quality data yet", "暂无质量检测数据")) }
                    }
                }
                1 -> {
                    if (q != null) {
                        item {
                            RiskGaugeCard(
                                title = "Scamalytics",
                                value = q.scamalyticsScore ?: "—",
                                caption = q.scamalyticsRisk,
                                progress = riskPercent(q.scamalyticsScore, 100f),
                                icon = Icons.Default.Security,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        item {
                            RiskGaugeCard(
                                title = "ProxyCheck",
                                value = formatRiskPercent(q.proxyCheckRisk, 100f),
                                caption = listOfNotNull(q.proxyCheckProxy, q.proxyCheckType).joinToString(" · ").takeIf { it.isNotBlank() },
                                progress = riskPercent(q.proxyCheckRisk, 100f),
                                icon = Icons.Default.Shield,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(text("ProxyCheck details", "ProxyCheck 详情"), style = MaterialTheme.typography.titleMedium)
                                    QualityDetailRow(text("Risk", "风险"), q.proxyCheckRisk ?: "—")
                                    QualityDetailRow(text("Proxy", "代理"), q.proxyCheckProxy ?: "—")
                                    QualityDetailRow(text("Type", "类型"), q.proxyCheckType ?: "—")
                                }
                            }
                        }
                    } else if (!busy) {
                        item { EmptyState(text("No quality data yet", "暂无质量检测数据")) }
                    }
                }
                2 -> {
                    if (q != null) {
                        item { SectionTitle(text("IP-API", "IP-API")) }
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    QualityDetailRow(text("ISP", "运营商"), q.ipApiISP ?: "—")
                                    QualityDetailRow(text("ASN", "ASN"), q.asn ?: "—")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        QualityStatusPill(text("Proxy", "代理"), q.ipApiProxy, alertWhenTrue = true)
                                        QualityStatusPill(text("Hosting", "托管"), q.ipApiHosting, alertWhenTrue = true)
                                        QualityStatusPill(text("Mobile", "移动网络"), q.ipApiMobile, alertWhenTrue = false)
                                    }
                                }
                            }
                        }
                        item { InfoCard(text("Checked IP", "检测 IP"), compactIpAddress(q.ip), icon = Icons.Default.Public) }
                    } else if (!busy) {
                        item { EmptyState(text("No quality data yet", "暂无质量检测数据")) }
                    }
                }
                else -> {
                    if (q != null && q.sources.isNotEmpty()) {
                        item { SectionTitle(text("Data sources", "数据来源")) }
                        items(q.sources, key = { it.name }) { source ->
                            QualitySourceCard(source)
                        }
                    } else if (!busy) {
                        item { EmptyState(text("No source data yet", "暂无数据源结果")) }
                    }
                }
            }
        }
    }
}

private fun leadingNodeFlag(name: String): String {
    val value = name.trimStart()
    if (value.isEmpty()) return ""
    val first = value.codePointAt(0)
    if (first in 0x1F1E6..0x1F1FF) {
        val next = Character.charCount(first)
        if (next < value.length && value.codePointAt(next) in 0x1F1E6..0x1F1FF)
            return value.substring(0, next + Character.charCount(value.codePointAt(next)))
        return ""
    }
    val code = value.take(2)
    if (code.length != 2 || code.any { it !in 'A'..'Z' }) return ""
    return buildString { code.forEach { append(Character.toChars(0x1F1E6 + it.code - 'A'.code)) } }
}
