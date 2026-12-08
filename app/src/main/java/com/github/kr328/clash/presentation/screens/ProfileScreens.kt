package com.github.kr328.clash.presentation.screens

import androidx.activity.compose.BackHandler
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.kr328.clash.presentation.FeatureViewModel
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.settings.UiPreferences
import com.github.kr328.clash.service.settings.SubscriptionAnnotation
import kotlinx.coroutines.CancellationException
import java.text.DateFormat
import java.util.Date

@Composable private fun relativeUpdateTime(timestamp:Long):String {
    val diff=(System.currentTimeMillis()-timestamp).coerceAtLeast(0)
    val minutes=diff/60_000
    val hours=diff/3_600_000
    val days=diff/86_400_000
    val months=days/30
    val years=days/365
    return when {
        minutes<1->text("just now","刚刚")
        minutes<60->text("$minutes minutes ago","$minutes 分钟前")
        hours<24->text("$hours hours ago","$hours 小时前")
        days<30->text("$days days ago","$days 天前")
        months<12->text("$months months ago","$months 个月前")
        else->text("$years years ago","$years 年前")
    }
}

@Composable fun ProfilesScreen(onEdit: (String)->Unit, onCreate: ()->Unit, preferences: UiPreferences, query: String, onPreferences: ((UiPreferences)->UiPreferences)->Unit, model: FeatureViewModel = viewModel()) {
    val profiles by model.profiles.collectAsStateWithLifecycle(); val busy by model.busy.collectAsStateWithLifecycle(); val error by model.error.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<Profile?>(null) }
    var sharing by remember { mutableStateOf<Profile?>(null) }
    var annotating by remember { mutableStateOf<Profile?>(null) }
    var updatingIds by remember { mutableStateOf(emptySet<String>()) }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(Unit) { model.loadProfiles() }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(start=20.dp,end=20.dp,top=4.dp,bottom=96.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(error!=null) item { ErrorState(error!!){model.loadProfiles()} }
            if(busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if(profiles.isEmpty()&&!busy) item { EmptyState(text("Add a subscription to get started","添加订阅后开始连接")){Button(onClick=onCreate){Text(text("Add subscription","添加订阅"))}} }
        items(profiles.filter { p -> val annotation=preferences.subscriptionMetadata[p.uuid.toString()]; p.name.contains(query,true) || annotation?.tag?.contains(query,true)==true || annotation?.note?.contains(query,true)==true },key={it.uuid.toString()}) { p ->
            val updating = p.uuid.toString() in updatingIds
            val cardAlpha by animateFloatAsState(if (updating) 0.55f else 1f, label = "profileCardAlpha")
            ElevatedCard(Modifier.fillMaxWidth().graphicsLayer { alpha = cardAlpha }) {
                var menu by remember(p.uuid) { mutableStateOf(false) }
                Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    if (updating) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            Text(text("Updating…", "更新中…"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        RadioButton(p.active,modifier=Modifier.size(24.dp),enabled=p.imported&&!busy,onClick={model.action{model.repository.activate(p);model.loadProfiles()}})
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                                Icon(when(p.type){Profile.Type.Url->Icons.Default.Link;Profile.Type.File->Icons.Default.Description;else->Icons.Default.Extension},null,Modifier.size(14.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(when(p.type){Profile.Type.Url->text("Link","链接");Profile.Type.File->text("Local file","本地文件");else->text("External provider","外部 Provider")},style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Box {
                            IconButton(onClick={menu=true}) { Icon(Icons.Default.MoreVert, text("More", "更多")) }
                            DropdownMenu(menu,{menu=false}) {
                                DropdownMenuItem(text={Text(text("Edit","编辑"))},leadingIcon={Icon(Icons.Default.Edit,null)},onClick={menu=false;onEdit(p.uuid.toString())})
                                DropdownMenuItem(text={Text(text("Update","更新"))},leadingIcon={Icon(Icons.Default.Refresh,null)},enabled=!busy&&p.imported&&p.type!=Profile.Type.File,onClick={
                                    menu=false
                                    val id=p.uuid.toString()
                                    updatingIds=updatingIds+id
                                    model.action{
                                        try{
                                            model.repository.update(p)
                                            model.profiles.value=model.repository.profiles()
                                        }finally{
                                            updatingIds=updatingIds-id
                                        }
                                    }
                                })
                                DropdownMenuItem(text={Text(text("Tag and note","标签和备注"))},leadingIcon={Icon(Icons.Default.Label,null)},onClick={menu=false;annotating=p})
                                DropdownMenuItem(text={Text(text("Duplicate","复制"))},leadingIcon={Icon(Icons.Default.ContentCopy,null)},enabled=!busy&&p.imported,onClick={menu=false;model.action{onEdit(model.repository.clone(p))}})
                                DropdownMenuItem(text={Text(text("Share QR code","分享二维码"))},leadingIcon={Icon(Icons.Default.QrCode,null)},enabled=p.type==Profile.Type.Url&&p.source.isNotBlank(),onClick={menu=false;sharing=p})
                                HorizontalDivider()
                                DropdownMenuItem(text={Text(text("Delete","删除"),color=MaterialTheme.colorScheme.error)},leadingIcon={Icon(Icons.Default.Delete,null,tint=MaterialTheme.colorScheme.error)},onClick={menu=false;deleting=p})
                            }
                        }
                    }
                    if(p.total>0) {
                        val used=p.upload+p.download
                        val percent=((used.toDouble()/p.total)*100).toInt().coerceIn(0,100)
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){Icon(Icons.Default.DataUsage,null,Modifier.size(14.dp),tint=MaterialTheme.colorScheme.primary);Text("${text("Traffic","流量")} ${bytes(used)} / ${bytes(p.total)} · $percent%",style=MaterialTheme.typography.bodySmall)}
                        LinearProgressIndicator(progress={((used.toFloat()/p.total).coerceIn(0f,1f))},modifier=Modifier.fillMaxWidth().height(3.dp))
                    }
                    if(p.expire>0) {
                        MetricDetail(Icons.Default.Event,text("Remaining","剩余"),formatRemainingTime(p.expire))
                    }
                    if(p.updatedAt>0) MetricDetail(Icons.Default.Update,text("Updated","更新"),relativeUpdateTime(p.updatedAt))
                }
            }
        }
        }
        if (!busy && profiles.any { it.imported && it.type != Profile.Type.File }) {
            ExtendedFloatingActionButton(
                onClick = {
                    val targets = profiles.filter { it.imported && it.type != Profile.Type.File }
                    val ids = targets.map { it.uuid.toString() }.toSet()
                    updatingIds = updatingIds + ids
                    model.action {
                        try {
                            var failure: Exception? = null
                            targets.forEach { profile ->
                                val id = profile.uuid.toString()
                                try {
                                    model.repository.update(profile)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    failure = e
                                } finally {
                                    updatingIds = updatingIds - id
                                }
                            }
                            model.profiles.value = model.repository.profiles()
                            failure?.let { throw it }
                        } finally {
                            updatingIds = updatingIds - ids
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                text = { Text(text("Update all", "全部更新")) },
            )
        }
    }
    annotating?.let { p ->
        val original = preferences.subscriptionMetadata[p.uuid.toString()] ?: SubscriptionAnnotation()
        var tag by rememberSaveable(p.uuid.toString()) { mutableStateOf(original.tag) }
        var note by rememberSaveable(p.uuid.toString()) { mutableStateOf(original.note) }
        AlertDialog(onDismissRequest={annotating=null}, title={Text(text("Tag and note", "标签和备注"))}, text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(tag,{if(it.length<=256)tag=it},label={Text(text("Tag", "标签"))},singleLine=true)
                OutlinedTextField(note,{if(it.length<=4096)note=it},label={Text(text("Note", "备注"))})
            }
        }, confirmButton={TextButton(onClick={val id=p.uuid.toString();val value=SubscriptionAnnotation(tag,note);val remove=tag.isBlank()&&note.isBlank();onPreferences { ui -> ui.copy(subscriptionMetadata=if(remove) ui.subscriptionMetadata-id else ui.subscriptionMetadata+(id to value)) };annotating=null}){Text(text("Save", "保存"))}}, dismissButton={TextButton(onClick={annotating=null}){Text(text("Cancel", "取消"))}})
    }
    sharing?.let { p ->
        val bitmap = remember(p.source) { runCatching {
            val matrix = QRCodeWriter().encode(p.source, BarcodeFormat.QR_CODE, 512, 512)
            val pixels = IntArray(512 * 512) { i -> if (matrix[i % 512, i / 512]) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
            Bitmap.createBitmap(pixels, 512, 512, Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull() }
        AlertDialog(onDismissRequest = { sharing = null }, title = { Text(p.name) }, text = {
            if (bitmap != null) Image(bitmap, contentDescription = text("Subscription QR code", "订阅二维码"), modifier = Modifier.fillMaxWidth())
            else Text(text("Unable to generate QR code", "无法生成二维码"))
        }, confirmButton = { TextButton(onClick = {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, p.name)
                .putExtra(Intent.EXTRA_TEXT, p.source)
            val chooser = Intent.createChooser(send, p.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(chooser) }
        }) { Text(text("Share", "分享")) } }, dismissButton = { TextButton(onClick = { clipboard.setText(AnnotatedString(p.source)); sharing = null }) { Text(text("Copy link", "复制链接")) } })
    }
    deleting?.let{ p -> ConfirmDialog(text("Delete subscription?","删除订阅？"),p.name,{deleting=null}){deleting=null;model.action{model.repository.delete(p);model.loadProfiles()}} }
}

@Composable fun NewProfileScreen(onCreated:(String)->Unit,onScan:()->Unit,onImportFile:()->Unit,onExternal:()->Unit,model:FeatureViewModel=viewModel()) {
    var name by rememberSaveable{mutableStateOf("")};var url by rememberSaveable{mutableStateOf("")}
    val busy by model.busy.collectAsStateWithLifecycle();val error by model.error.collectAsStateWithLifecycle()
    LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item{Text(text("Your connection, your rules","由你掌控连接规则"),style=MaterialTheme.typography.headlineMedium)}
        item{OutlinedTextField(name,{name=it},Modifier.fillMaxWidth(),label={Text(text("Name","名称"))},singleLine=true)}
        item{OutlinedTextField(url,{url=it},Modifier.fillMaxWidth(),label={Text(text("Subscription URL","订阅链接"))},singleLine=true)}
        item{Button(enabled=!busy&&url.isNotBlank(),onClick={model.action{onCreated(model.repository.create(Profile.Type.Url,name.ifBlank{"Subscription"},url.trim()))}},modifier=Modifier.fillMaxWidth()){Text(text("Continue","继续"))}}
        if(error!=null)item{ErrorState(error!!){model.error.value=null}}
        item{SectionTitle(text("Other sources","其他来源"))}
        item{InfoCard(text("Scan QR code","扫描二维码"),onClick=onScan,icon=Icons.Default.QrCodeScanner)}
        item{InfoCard(text("Import a configuration file","导入配置文件"),onClick=onImportFile,icon=Icons.Default.FolderOpen)}
        item{InfoCard(text("Create local configuration","新建本地配置"),onClick={model.action{onCreated(model.repository.create(Profile.Type.File,name.ifBlank{"Local configuration"}))}},icon=Icons.Default.NoteAdd)}
        item{InfoCard(text("External profile providers","外部配置提供程序"),onClick=onExternal,icon=Icons.Default.Extension)}
    }
}

@Composable fun ProfileEditorScreen(id:String,onBack:()->Unit,onFiles:(String)->Unit,model:FeatureViewModel=viewModel()) {
    val profile by model.profile.collectAsStateWithLifecycle();val busy by model.busy.collectAsStateWithLifecycle();val error by model.error.collectAsStateWithLifecycle();val done by model.committed.collectAsStateWithLifecycle();val progress by model.progress.collectAsStateWithLifecycle();val intervalDraft by model.profileIntervalDraft.collectAsStateWithLifecycle()
    var confirmExit by remember{mutableStateOf(false)};var showSecret by remember{mutableStateOf(false)}
    var filesVisited by rememberSaveable(id) { mutableStateOf(false) }
    LaunchedEffect(id){model.loadProfile(id)};LaunchedEffect(done){if(done)onBack()}
    BackHandler { if(filesVisited || profile!=model.loadedProfile)confirmExit=true else model.discardProfile(onBack) }
    val p=profile
    if(p==null){if(error!=null)ErrorState(error!!){model.loadProfile(id)}else BusyState();return}
    val intervalValid=model.isValidProfileInterval(intervalDraft)
    LazyColumn(contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item{OutlinedTextField(p.name,{s->model.editProfile{it.copy(name=s)}},Modifier.fillMaxWidth(),label={Text(text("Name","名称"))},enabled=!busy,singleLine=true)}
        if(p.type!=Profile.Type.File)item{OutlinedTextField(p.source,{s->model.editProfile{it.copy(source=s)}},Modifier.fillMaxWidth(),label={Text(text("Source URL","订阅地址"))},enabled=!busy)}
        item {
            OutlinedTextField(
                intervalDraft,
                { model.editProfileInterval(it) },
                Modifier.fillMaxWidth(),
                label = { Text(text("Update interval (minutes, 0 disables)", "更新间隔（分钟，0 为关闭）")) },
                supportingText = if (!intervalValid) {
                    { Text(text("Enter 0 or 15 to 525600 minutes", "请输入 0 或 15 到 525600 分钟")) }
                } else null,
                isError = !intervalValid,
                singleLine = true,
                enabled = !busy
            )
        }
        item{OutlinedTextField(p.ageSecretKey.orEmpty(),{s->model.editProfile{it.copy(ageSecretKey=s.ifBlank{null})}},Modifier.fillMaxWidth(),label={Text(text("age decryption key","age 解密密钥"))},visualTransformation=if(showSecret)androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),trailingIcon={IconButton(onClick={showSecret=!showSecret}){Icon(Icons.Default.Visibility,null)}},enabled=!busy)}
        item{InfoCard(text("Configuration and provider files","配置和 Provider 文件"),onClick={filesVisited=true;onFiles(id)},trailing={Icon(Icons.Default.FolderOpen,null)})}
        if(error!=null)item{ErrorState(error!!){model.error.value=null}}
        if(busy)item{LinearProgressIndicator(Modifier.fillMaxWidth());progress?.let{Text(it,style=MaterialTheme.typography.bodySmall)}}
        if (p.type != Profile.Type.File) {
            item {
                OutlinedButton(
                    onClick = { model.action { model.repository.update(p); model.refreshProfile(id) } },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Refresh, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (busy) text("Updating…", "更新中…") else text("Update now", "立即更新"))
                }
            }
        }
        item{Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){OutlinedButton(onClick={confirmExit=true},enabled=!busy,modifier=Modifier.weight(1f)){Text(text("Discard","放弃"))};Button(onClick={model.saveProfile()},enabled=!busy&&p.name.isNotBlank()&&intervalValid,modifier=Modifier.weight(1f)){Text(text("Save and validate","保存并验证"))}}}
    }
    if(confirmExit)ConfirmDialog(text("Discard changes?","放弃修改？"),text("Your saved configuration will not be changed.","已保存的配置不会改变。"),{confirmExit=false}){confirmExit=false;model.discardProfile(onBack)}
}
