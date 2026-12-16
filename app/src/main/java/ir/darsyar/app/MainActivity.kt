package ir.darsyar.app
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.*
import java.text.SimpleDateFormat
import java.util.concurrent.TimeUnit

private data class Task(val id:String,val title:String,val subject:String,val done:Boolean=false,val reminder:Long=0)
private data class Note(val id:String,val title:String,val subject:String,val body:String)
private data class Exam(val id:String,val title:String,val subject:String,val date:Long)
private val purple=Color(0xFF6658D3); private val ink=Color(0xFF202343); private val muted=Color(0xFF8589A5); private val canvas=Color(0xFFF5F4FC)
class MainActivity:ComponentActivity(){override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{App()}}}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun App(){
 val ctx=LocalContext.current;val prefs=remember{ctx.getSharedPreferences("darsyar",0)}
 fun read(k:String)=try{JSONArray(prefs.getString(k,"[]"))}catch(_:Exception){JSONArray()}
 var tasks by remember{mutableStateOf(List(read("tasks").length()){i->val o=read("tasks").optJSONObject(i)?:JSONObject();Task(o.optString("id"),o.optString("title"),o.optString("subject"),o.optBoolean("done"),o.optLong("reminder"))})}
 var notes by remember{mutableStateOf(List(read("notes").length()){i->val o=read("notes").optJSONObject(i)?:JSONObject();Note(o.optString("id"),o.optString("title"),o.optString("subject"),o.optString("body"))})}
 var exams by remember{mutableStateOf(List(read("exams").length()){i->val o=read("exams").optJSONObject(i)?:JSONObject();Exam(o.optString("id"),o.optString("title"),o.optString("subject"),o.optLong("date"))})}
 fun save(k:String,a:JSONArray){prefs.edit().putString(k,a.toString()).apply()}
 fun saveTasks(){val a=JSONArray();tasks.forEach{a.put(JSONObject().put("id",it.id).put("title",it.title).put("subject",it.subject).put("done",it.done).put("reminder",it.reminder))};save("tasks",a)}
 fun saveNotes(){val a=JSONArray();notes.forEach{a.put(JSONObject().put("id",it.id).put("title",it.title).put("subject",it.subject).put("body",it.body))};save("notes",a)}
 fun saveExams(){val a=JSONArray();exams.forEach{a.put(JSONObject().put("id",it.id).put("title",it.title).put("subject",it.subject).put("date",it.date))};save("exams",a)}
 var tab by remember{mutableIntStateOf(0)};var taskDlg by remember{mutableStateOf(false)};var noteDlg by remember{mutableStateOf(false)};var examDlg by remember{mutableStateOf(false)};var editing by remember{mutableStateOf<Note?>(null)}
 var seconds by remember{mutableIntStateOf(1500)};var running by remember{mutableStateOf(false)};var sessions by remember{mutableIntStateOf(prefs.getInt("sessions",0))}
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
 LaunchedEffect(Unit){if(android.os.Build.VERSION.SDK_INT>=33)permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)}
 LaunchedEffect(running){while(running&&seconds>0){kotlinx.coroutines.delay(1000);seconds--};if(seconds==0)running=false}
 val done=tasks.count{it.done}
 MaterialTheme(colorScheme=lightColorScheme(primary=purple,secondary=Color(0xFF22B99A),background=canvas,surface=Color.White)){
 CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl){
 Scaffold(containerColor=canvas,topBar={TopAppBar(title={Column{Text("درس‌یار ✨",fontWeight=FontWeight.ExtraBold,color=ink);Text("قدم‌های کوچک، موفقیت‌های بزرگ",style=MaterialTheme.typography.labelSmall,color=muted)}},actions={Icon(Icons.Default.School,null,tint=purple,modifier=Modifier.padding(16.dp).size(28.dp))},colors=TopAppBarDefaults.topAppBarColors(containerColor=canvas))},
 bottomBar={NavigationBar(containerColor=Color.White){NavigationBarItem(tab==0,{tab=0},{Icon(Icons.Default.Home,null)},label={Text("خانه")});NavigationBarItem(tab==1,{tab=1},{Icon(Icons.Default.StickyNote2,null)},label={Text("یادداشت")});NavigationBarItem(tab==2,{tab=2},{Icon(Icons.Default.Event,null)},label={Text("امتحان‌ها")});NavigationBarItem(tab==3,{tab=3},{Icon(Icons.Default.Timer,null)},label={Text("تمرکز")})}},
 floatingActionButton={if(tab<3)FloatingActionButton(onClick={when(tab){0->{taskDlg=true};1->{editing=null;noteDlg=true};else->{examDlg=true}}},containerColor=purple){Icon(Icons.Default.Add,"افزودن",tint=Color.White)}}
 ){p->
 when(tab){
 0->LazyColumn(Modifier.fillMaxSize().padding(p),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 item{Card(colors=CardDefaults.cardColors(containerColor=purple),shape=RoundedCornerShape(26.dp)){Column(Modifier.padding(20.dp)){Text("سلام قهرمان! 🌈",color=Color.White,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold);Text("امروز برای آینده‌ات چی می‌سازی؟",color=Color.White);Spacer(Modifier.height(15.dp));Text("$done از "+tasks.size+" کار انجام شده",color=Color.White);LinearProgressIndicator(progress={if(tasks.isEmpty())0f else done.toFloat()/tasks.size},modifier=Modifier.fillMaxWidth().padding(top=8.dp).height(8.dp),color=Color(0xFF8DF0D1),trackColor=Color.White.copy(.25f));Text((if(tasks.isEmpty())0 else done*100/tasks.size).toString()+"٪ پیشرفت",color=Color.White,modifier=Modifier.align(Alignment.End))}}}
 item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){StatBox("کل کارها",tasks.size.toString(),Modifier.weight(1f));StatBox("انجام‌شده",done.toString(),Modifier.weight(1f));StatBox("امتحان‌ها",exams.size.toString(),Modifier.weight(1f))}}
 item{Text("کارهای من",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=ink)}
 if(tasks.isEmpty())item{EmptyBox("هنوز کاری نداری 🎯","اولین تکلیفت رو با + اضافه کن.")}
 items(tasks,key={it.id}){t->Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(18.dp)){Row(Modifier.padding(8.dp),verticalAlignment=Alignment.CenterVertically){Checkbox(t.done,{v->tasks=tasks.map{if(it.id==t.id)it.copy(done=v)else it};saveTasks()});Column(Modifier.weight(1f)){Text(t.title,fontWeight=FontWeight.Bold,color=ink);Text(t.subject.ifBlank{"بدون درس مشخص"},color=purple,style=MaterialTheme.typography.labelMedium);if(t.reminder>0)Text("⏰ "+fmt(t.reminder),color=muted,style=MaterialTheme.typography.labelSmall)};IconButton(onClick={tasks=tasks.filterNot{it.id==t.id};saveTasks()}){Icon(Icons.Default.DeleteOutline,"حذف",tint=muted)}}}}
 val nearest=exams.filter{it.date>=System.currentTimeMillis()}.minByOrNull{it.date}
 if(nearest!=null)item{Card(colors=CardDefaults.cardColors(containerColor=Color(0xFFE4F6F0)),shape=RoundedCornerShape(18.dp)){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.AutoAwesome,null,tint=Color(0xFF22B99A));Spacer(Modifier.width(10.dp));Column{Text("نزدیک‌ترین امتحان",fontWeight=FontWeight.Bold,color=ink);Text(nearest.title+" · "+fmt(nearest.date),color=muted)}}}}
 }
 1->LazyColumn(Modifier.fillMaxSize().padding(p),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 item{Text("دفترچهٔ درسی 📚",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=ink);Text("خلاصه‌ها و نکته‌ها همیشه همراهتن.",color=muted)}
 if(notes.isEmpty())item{EmptyBox("دفترت هنوز سفیده ✍️","با + اولین یادداشتت رو بساز.")}
 items(notes,key={it.id}){n->Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth(),onClick={editing=n;noteDlg=true}){Column(Modifier.padding(16.dp)){Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.MenuBook,null,tint=purple);Spacer(Modifier.width(9.dp));Column(Modifier.weight(1f)){Text(n.title,fontWeight=FontWeight.Bold,color=ink);Text(n.subject.ifBlank{"عمومی"},color=purple,style=MaterialTheme.typography.labelSmall)};IconButton(onClick={notes=notes.filterNot{it.id==n.id};saveNotes()}){Icon(Icons.Default.DeleteOutline,"حذف",tint=muted)}};if(n.body.isNotBlank())Text(n.body,color=muted,modifier=Modifier.padding(top=8.dp),maxLines=5)}}}
 }
 2->LazyColumn(Modifier.fillMaxSize().padding(p),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 item{Text("تقویم امتحان‌ها 🗓️",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=ink);Text("برای روزهای مهم از قبل آماده شو.",color=muted)}
 if(exams.isEmpty())item{EmptyBox("امتحانی ثبت نشده 🎉","با + امتحانت رو اضافه کن.")}
 items(exams.sortedBy{it.date},key={it.id}){e->val days=((e.date-System.currentTimeMillis())/86400000L).toInt();Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(18.dp)){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.EventAvailable,null,tint=Color(0xFFCE744B));Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(e.title,fontWeight=FontWeight.Bold,color=ink);Text(e.subject,color=muted);Text(fmt(e.date),color=purple,style=MaterialTheme.typography.labelSmall)};Text(if(days<0)"گذشته" else if(days==0)"امروز" else "$days روز",color=purple,fontWeight=FontWeight.Bold);IconButton(onClick={exams=exams.filterNot{it.id==e.id};saveExams()}){Icon(Icons.Default.DeleteOutline,"حذف",tint=muted)}}}}
 }
 else->Column(Modifier.fillMaxSize().padding(p).padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
 Text("اتاق تمرکز 🧠",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=ink);Text("فقط تویی و هدفی که داری!",color=muted);Spacer(Modifier.height(25.dp))
 Box(Modifier.size(250.dp).background(Color.White,CircleShape),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.SelfImprovement,null,tint=Color(0xFF22B99A),modifier=Modifier.size(34.dp));Text(String.format(Locale.US,"%02d:%02d",seconds/60,seconds%60),style=MaterialTheme.typography.displayLarge,fontWeight=FontWeight.ExtraBold,color=purple);Text("تایمر پومودورو",color=muted)}}
 Spacer(Modifier.height(22.dp));Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={if(!running&&seconds==0)seconds=1500 else running=!running}){Text(if(running)"مکث" else "شروع")};OutlinedButton(onClick={running=false;seconds=1500}){Text("تنظیم مجدد")};OutlinedButton(onClick={running=false;seconds=1500;sessions++;prefs.edit().putInt("sessions",sessions).apply()}){Text("ثبت جلسه")}}
 Text("🔥 $sessions جلسه تمرکز تا الان",color=purple,fontWeight=FontWeight.Bold,modifier=Modifier.padding(16.dp));Text("۲۵ دقیقه تلاش، ۵ دقیقه استراحت 🌿",color=muted)
 }
 }
 }
 if(taskDlg)TaskDialog({taskDlg=false}){title,subject,reminder->val t=Task(UUID.randomUUID().toString(),title,subject,false,reminder);tasks=tasks+t;saveTasks();if(reminder>System.currentTimeMillis())schedule(ctx,t);taskDlg=false}
 if(noteDlg)NoteDialog(editing,{noteDlg=false;editing=null}){title,subject,body->val old=editing;notes=if(old==null)notes+Note(UUID.randomUUID().toString(),title,subject,body)else notes.map{if(it.id==old.id)old.copy(title=title,subject=subject,body=body)else it};saveNotes();noteDlg=false;editing=null}
 if(examDlg)ExamDialog({examDlg=false}){title,subject,date->exams=exams+Exam(UUID.randomUUID().toString(),title,subject,date);saveExams();examDlg=false}
 }
 }
}
@Composable private fun StatBox(label:String,value:String,modifier:Modifier){Card(modifier,colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(16.dp)){Column(Modifier.padding(10.dp).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.AutoGraph,null,tint=purple);Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=ink);Text(label,style=MaterialTheme.typography.labelSmall,color=muted)}}}
@Composable private fun EmptyBox(title:String,sub:String){Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp)){Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.AutoAwesome,null,tint=purple,modifier=Modifier.size(32.dp));Text(title,fontWeight=FontWeight.Bold,color=ink);Text(sub,color=muted,style=MaterialTheme.typography.bodySmall)}}}
@Composable private fun TaskDialog(dismiss:()->Unit,save:(String,String,Long)->Unit){val c=LocalContext.current;var title by remember{mutableStateOf("")};var subject by remember{mutableStateOf("")};var reminder by remember{mutableLongStateOf(0L)}
 AlertDialog(onDismissRequest=dismiss,title={Text("کار تازه ✨")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(title,{title=it},label={Text("عنوان تکلیف")},singleLine=true);OutlinedTextField(subject,{subject=it},label={Text("نام درس")},singleLine=true);OutlinedButton(onClick={val cal=Calendar.getInstance().apply{add(Calendar.HOUR,1)};DatePickerDialog(c,{_,y,m,d->cal.set(y,m,d);TimePickerDialog(c,{_,h,min->cal.set(Calendar.HOUR_OF_DAY,h);cal.set(Calendar.MINUTE,min);reminder=cal.timeInMillis},cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),true).show()},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.NotificationsActive,null);Text(if(reminder==0L)"تنظیم یادآور" else fmt(reminder))}}},confirmButton={TextButton(onClick={if(title.isNotBlank())save(title.trim(),subject.trim(),reminder)}){Text("ذخیره")}},dismissButton={TextButton(onClick=dismiss){Text("انصراف")}})}
@Composable private fun NoteDialog(initial:Note?,dismiss:()->Unit,save:(String,String,String)->Unit){var title by remember(initial){mutableStateOf(initial?.title?:"")};var subject by remember(initial){mutableStateOf(initial?.subject?:"")};var body by remember(initial){mutableStateOf(initial?.body?:"")}
 AlertDialog(onDismissRequest=dismiss,title={Text(if(initial==null)"یادداشت جدید 📝" else "ویرایش یادداشت")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(title,{title=it},label={Text("عنوان")},singleLine=true);OutlinedTextField(subject,{subject=it},label={Text("درس یا موضوع")},singleLine=true);OutlinedTextField(body,{body=it},label={Text("متن یادداشت")},minLines=4)}},confirmButton={TextButton(onClick={if(title.isNotBlank())save(title.trim(),subject.trim(),body.trim())}){Text("ذخیره")}},dismissButton={TextButton(onClick=dismiss){Text("انصراف")}})}
@Composable private fun ExamDialog(dismiss:()->Unit,save:(String,String,Long)->Unit){val c=LocalContext.current;var title by remember{mutableStateOf("")};var subject by remember{mutableStateOf("")};var date by remember{mutableLongStateOf(0L)}
 AlertDialog(onDismissRequest=dismiss,title={Text("ثبت امتحان 📅")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){OutlinedTextField(title,{title=it},label={Text("نام امتحان")},singleLine=true);OutlinedTextField(subject,{subject=it},label={Text("درس")},singleLine=true);OutlinedButton(onClick={val cal=Calendar.getInstance();DatePickerDialog(c,{_,y,m,d->cal.set(y,m,d,9,0);date=cal.timeInMillis},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.CalendarMonth,null);Text(if(date==0L)"انتخاب تاریخ" else fmt(date))}}},confirmButton={TextButton(onClick={if(title.isNotBlank()&&date>0)save(title.trim(),subject.trim(),date)}){Text("ذخیره")}},dismissButton={TextButton(onClick=dismiss){Text("انصراف")}})}
private fun fmt(t:Long)=SimpleDateFormat("yyyy/MM/dd - HH:mm",Locale("fa")).format(Date(t))
private fun schedule(ctx:android.content.Context,t:Task){val data=Data.Builder().putString("title",t.title).putString("subject",t.subject).build();val req=OneTimeWorkRequestBuilder<ReminderWorker>().setInputData(data).setInitialDelay((t.reminder-System.currentTimeMillis()).coerceAtLeast(0),TimeUnit.MILLISECONDS).build();WorkManager.getInstance(ctx).enqueueUniqueWork("reminder-"+t.id,ExistingWorkPolicy.REPLACE,req)}


private class ReminderWorker(context: android.content.Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val title = inputData.getString("title") ?: "یادآوری درس‌یار"
        val subject = inputData.getString("subject").orEmpty()
        val manager = applicationContext.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val channelId = "darsyar_reminders"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                channelId,
                "یادآورهای درس‌یار",
                android.app.NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }
        val intent = android.content.Intent(applicationContext, MainActivity::class.java)
        val pendingIntent = android.app.PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val notification = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            android.app.Notification.Builder(applicationContext, channelId)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(applicationContext)
        }.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(if (subject.isBlank()) "زمان انجام کار رسیده است." else "درس: $subject")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        manager.notify(System.currentTimeMillis().toInt(), notification)
        return Result.success()
    }
}
