package ir.darsyar.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.work.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

private data class PlanItem(
    val id:String, val title:String, val subject:String, val kind:String,
    val date:Long, val done:Boolean=false, val level:String="متوسط", val generated:Boolean=false, val durationMinutes:Int=0, val parentId:String=""
)
private data class StudyFile(val id:String,val name:String,val subject:String,val uri:String,val topic:String="")
private val purple=Color(0xFF5C54CF)
private val ink=Color(0xFF202343)
private val muted=Color(0xFF8589A5)
private val canvas=Color(0xFFF4F5FC)
private val teal=Color(0xFF20B99A)
private val orange=Color(0xFFFFA64D)

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{DarsYarApp()}}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun DarsYarApp(){
    val ctx= LocalContext.current
    val prefs= remember{ctx.getSharedPreferences("darsyar",0)}
    fun readArray(key:String)=try{JSONArray(prefs.getString(key,"[]"))}catch(_:Exception){JSONArray()}
    var plans by remember {
        val a=readArray("plans")
        mutableStateOf(List(a.length()){i->
            val o=a.optJSONObject(i)?:JSONObject()
            PlanItem(o.optString("id"),o.optString("title"),o.optString("subject"),o.optString("kind"),o.optLong("date"),o.optBoolean("done"),o.optString("level","متوسط"),o.optBoolean("generated"),o.optInt("durationMinutes",0),o.optString("parentId",""))
        })
    }
    var pendingFileSubject by remember{mutableStateOf("")}
    var pendingFileTopic by remember{mutableStateOf("")}
    var selectedCourse by remember{mutableStateOf<String?>(null)}
    var notes by remember {
        val stored=try{JSONObject(prefs.getString("courseNotes","{}"))}catch(_:Exception){JSONObject()}
        val keys=stored.names()
        mutableStateOf((0 until (keys?.length() ?: 0)).associate{index->val key=keys?.optString(index).orEmpty();key to stored.optString(key)})
    }
    fun saveNotes(){
        val obj=JSONObject()
        notes.forEach{(course,content)->obj.put(course,content)}
        prefs.edit().putString("courseNotes",obj.toString()).apply()
    }
    var files by remember {
        val a=readArray("files")
        mutableStateOf(List(a.length()){i->
            val o=a.optJSONObject(i)?:JSONObject()
            StudyFile(o.optString("id"),o.optString("name"),o.optString("subject"),o.optString("uri"),o.optString("topic"))
        })
    }
    fun savePlans(){
        val a=JSONArray()
        plans.forEach{a.put(JSONObject().put("id",it.id).put("title",it.title).put("subject",it.subject).put("kind",it.kind).put("date",it.date).put("done",it.done).put("level",it.level).put("generated",it.generated).put("durationMinutes",it.durationMinutes).put("parentId",it.parentId))}
        prefs.edit().putString("plans",a.toString()).apply()
    }
    fun saveFiles(){
        val a=JSONArray()
        files.forEach{a.put(JSONObject().put("id",it.id).put("name",it.name).put("subject",it.subject).put("uri",it.uri).put("topic",it.topic))}
        prefs.edit().putString("files",a.toString()).apply()
    }

    var tab by remember{mutableIntStateOf(0)}
    var showAdd by remember{mutableStateOf(false)}
    var calendarMode by remember{mutableStateOf("هفتگی")}
    var selectedDay by remember{mutableLongStateOf(dayStart(System.currentTimeMillis()))}
    var focusMinutes by remember{mutableIntStateOf(prefs.getInt("focusMinutes",25))}
    var breakMinutes by remember{mutableIntStateOf(prefs.getInt("breakMinutes",5))}
    var focusIsBreak by remember{mutableStateOf(false)}
    var focusTarget by remember{mutableStateOf("")}
    var seconds by remember{mutableIntStateOf(focusMinutes*60)}
    var running by remember{mutableStateOf(false)}
    var sessions by remember{mutableIntStateOf(prefs.getInt("sessions",0))}
    val filePicker= rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->
        uris.forEach{uri->
            try{ctx.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}catch(_:Exception){}
            val name=uri.lastPathSegment?.substringAfterLast('/')?.takeIf{it.isNotBlank()}?: "فایل درسی"
            files=files+StudyFile(UUID.randomUUID().toString(),name,pendingFileSubject,uri.toString(),pendingFileTopic)
        }
        saveFiles()
    }
    val permission= rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    LaunchedEffect(Unit){if(android.os.Build.VERSION.SDK_INT>=33)permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)}
    LaunchedEffect(running){
        while(running&&seconds>0){kotlinx.coroutines.delay(1000);seconds--}
        if(seconds==0)running=false
    }

    MaterialTheme(colorScheme=lightColorScheme(primary=purple,secondary=teal,background=canvas,surface=Color.White)){
        CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl){
            Scaffold(
                containerColor=canvas,
                topBar={TopAppBar(
                    title={Column{Text("درس‌یار ✨",fontWeight=FontWeight.ExtraBold,color=ink);Text("برنامه‌ریزی هوشمند، قدم‌به‌قدم",style=MaterialTheme.typography.labelSmall,color=muted)}},
                    actions={Icon(Icons.Default.School,null,tint=purple,modifier=Modifier.padding(16.dp).size(28.dp))},
                    colors=TopAppBarDefaults.topAppBarColors(containerColor=canvas)
                )},
                bottomBar={NavigationBar(containerColor=Color.White){
                    NavigationBarItem(tab==0,{tab=0},{Icon(Icons.Default.Home,null)},label={Text("خانه")})
                    NavigationBarItem(tab==1,{tab=1},{Icon(Icons.Default.CalendarMonth,null)},label={Text("تقویم")})
                    NavigationBarItem(tab==2,{tab=2;selectedCourse=null},{Icon(Icons.Default.MenuBook,null)},label={Text("جزوه")})
                    NavigationBarItem(tab==3,{tab=3},{Icon(Icons.Default.Timer,null)},label={Text("تمرین")})
                }},
                floatingActionButton={
                    when(tab){
                        0,1->FloatingActionButton(onClick={showAdd=true},containerColor=purple){Icon(Icons.Default.Add,"افزودن",tint=Color.White)}
                    }
                }
            ){padding->
                when(tab){
                    0->HomeScreen(plans,files,notes,padding,
                        onToggle={item->plans=plans.map{if(it.id==item.id)it.copy(done=!it.done)else it};savePlans()},
                        onDelete={item->plans=plans.filterNot{it.id==item.id};savePlans()},onAdd={showAdd=true},
                        onOpenCourse={course->selectedCourse=course;tab=2},hasNotebook={course->notes.containsKey(course)||files.any{it.subject==course}},
                        onPractice={item->focusTarget=item.subject+" · "+item.title;focusMinutes=if(item.durationMinutes>0)item.durationMinutes else 45;seconds=focusMinutes*60;focusIsBreak=false;running=true;tab=3})
                    1->CalendarScreen(plans,padding,calendarMode,selectedDay,
                        onMode={calendarMode=it},onDay={selectedDay=it},onAdd={showAdd=true},
                        onToggle={item->plans=plans.map{if(it.id==item.id)it.copy(done=!it.done)else it};savePlans()},
                        onDelete={item->plans=plans.filterNot{it.id==item.id};savePlans()},onOpenCourse={course->selectedCourse=course;tab=2},
                        hasNotebook={course->notes.containsKey(course)||files.any{it.subject==course}},
                        onPractice={item->focusTarget=item.subject+" · "+item.title;focusMinutes=if(item.durationMinutes>0)item.durationMinutes else 45;seconds=focusMinutes*60;focusIsBreak=false;running=true;tab=3})
                    2->{
                        val openFile:(StudyFile)->Unit={f->try{val u=android.net.Uri.parse(f.uri);val i=Intent(Intent.ACTION_VIEW).setDataAndType(u,ctx.contentResolver.getType(u)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);ctx.startActivity(i)}catch(_:Exception){}}
                        val course=selectedCourse
                        if(course==null)CoursesScreen(files,plans,notes,padding,onOpenCourse={selectedCourse=it})
                        else CourseNotebookScreen(course,files,notes[course].orEmpty(),padding,
                            onBack={selectedCourse=null},
                            onNoteChange={value->notes=notes+(course to value);saveNotes()},
                            onAddAttachment={pendingFileSubject=course;pendingFileTopic="";filePicker.launch(arrayOf("*/*"))},
                            onOpenFile=openFile,
                            onDeleteFile={f->files=files.filterNot{it.id==f.id};saveFiles()})
                    }
                    else->FocusScreen(padding,seconds,running,sessions,plans,focusMinutes,breakMinutes,focusIsBreak,focusTarget,
                        onTarget={focusTarget=it},
                        onFocusMinutes={focusMinutes=it;focusIsBreak=false;seconds=it*60;running=false;prefs.edit().putInt("focusMinutes",it).apply()},
                        onBreakMinutes={breakMinutes=it;prefs.edit().putInt("breakMinutes",it).apply()},
                        onToggle={running=!running},onReset={running=false;seconds=(if(focusIsBreak)breakMinutes else focusMinutes)*60},
                        onFinish={running=false;sessions++;prefs.edit().putInt("sessions",sessions).apply();if(focusTarget.isNotBlank()){val chosen=plans.firstOrNull{focusTarget==it.subject+" · "+it.title};if(chosen!=null){plans=plans.map{if(it.id==chosen.id)it.copy(done=true)else it};savePlans()}};focusIsBreak=!focusIsBreak;seconds=(if(!focusIsBreak)breakMinutes else focusMinutes)*60},
                        onResetSessions={sessions=0;prefs.edit().putInt("sessions",0).apply()})
                }
            }
            if(showAdd)PlanDialog(
                availableCourses=(plans.map{it.subject}+files.map{it.subject}+notes.keys).filter{it.isNotBlank()}.distinct().sorted(),dismiss={showAdd=false},
                onSave={title,subject,kind,date,level,repeatUntil,manualBoost,practiceMinutes,boostFrequency,boostPeriod,classDays->
                    if(kind=="کلاس"){
                        val endDay=dayStart(repeatUntil);var cursor=dayStart(System.currentTimeMillis())
                        while(cursor<=endDay){
                            val dc=Calendar.getInstance().apply{timeInMillis=cursor}
                            if(dc.get(Calendar.DAY_OF_WEEK) in classDays){
                                val tc=Calendar.getInstance().apply{timeInMillis=date}
                                dc.set(Calendar.HOUR_OF_DAY,tc.get(Calendar.HOUR_OF_DAY));dc.set(Calendar.MINUTE,tc.get(Calendar.MINUTE));dc.set(Calendar.SECOND,0);dc.set(Calendar.MILLISECOND,0)
                                val classTime=dc.timeInMillis
                                if(classTime>System.currentTimeMillis()){
                                    val occurrence=PlanItem(UUID.randomUUID().toString(),subject,subject,"کلاس",classTime,false,level,false)
                                    plans=plans+occurrence;scheduleReminders(ctx,occurrence)
                                }
                            }
                            cursor=addDays(cursor,1)
                        }
                        savePlans()
                    }else{
                        val item=PlanItem(UUID.randomUUID().toString(),title,subject,kind,date,false,level,false)
                        plans=plans+item;savePlans();scheduleReminders(ctx,item)
                    if(kind=="امتحان"){
                        val now=System.currentTimeMillis()
                        val daysLeft=((dayStart(date)-dayStart(now))/TimeUnit.DAYS.toMillis(1)).toInt().coerceAtLeast(1)
                        val sessionsPerWeek=if(manualBoost)boostFrequency else when(level){"ضعیف"->7;"متوسط"->4;else->2}
                        val spacing=if(boostPeriod=="ماه") (30.0/sessionsPerWeek).toInt().coerceAtLeast(1) else (7.0/sessionsPerWeek).toInt().coerceAtLeast(1)
                        val targetCount=if(manualBoost) kotlin.math.ceil(daysLeft.toDouble()/spacing).toInt().coerceAtLeast(1)
                            else (if(level=="ضعیف")3 else if(level=="متوسط")2 else 1)*daysLeft.coerceAtMost(7).coerceAtLeast(1)
                        val candidateHours=listOf(8,10,12,14,16,18,20,21)
                        var created=0
                        var sessionNo=1
                        var dayOffset=spacing
                        while(created<targetCount && dayOffset<=daysLeft){
                            val studyDay=dayStart(date)-TimeUnit.DAYS.toMillis(dayOffset.toLong())
                            var chosenTime:Long?=null
                            for(hour in candidateHours){
                                val slotCalendar=Calendar.getInstance()
                                slotCalendar.timeInMillis=studyDay
                                slotCalendar.set(Calendar.HOUR_OF_DAY,hour)
                                slotCalendar.set(Calendar.MINUTE,0)
                                slotCalendar.set(Calendar.SECOND,0)
                                slotCalendar.set(Calendar.MILLISECOND,0)
                                val candidate=slotCalendar.timeInMillis
                                val sessionEnd=candidate+TimeUnit.MINUTES.toMillis(practiceMinutes.toLong())
                                val collides=plans.any{existing->
                                    val existingDuration=if(existing.generated)practiceMinutes else when(existing.kind){"کلاس"->90;"امتحان"->120;else->60}
                                    val existingEnd=existing.date+TimeUnit.MINUTES.toMillis(existingDuration.toLong())
                                    candidate<existingEnd && existing.date<sessionEnd
                                }
                                if(candidate>now+TimeUnit.MINUTES.toMillis(1) && !collides){chosenTime=candidate;break}
                            }
                            if(chosenTime!=null){
                                val study=PlanItem(UUID.randomUUID().toString(),"جلسه تقویتی "+subject+" · "+sessionNo,subject,"مطالعه",chosenTime,false,if(manualBoost)"برنامه‌ریزی شخصی" else level,true,practiceMinutes,item.id)
                                plans=plans+study
                                scheduleSingle(ctx,study,"جلسه تقویتی "+subject+" · "+practiceMinutes+" دقیقه")
                                created++;sessionNo++
                            }
                            dayOffset+=spacing
                        }
                        // اگر فاصلهٔ انتخابی به روزهای باقی‌مانده نرسید، روزهای آزاد نزدیک‌تر را هم بررسی کن.
                        if(created<targetCount){
                            for(offset in 1..daysLeft){
                                if(created>=targetCount)break
                                val studyDay=dayStart(date)-TimeUnit.DAYS.toMillis(offset.toLong())
                                if(plans.any{it.generated && it.subject==subject && dayStart(it.date)==studyDay})continue
                                for(hour in candidateHours){
                                    val slotCalendar = Calendar.getInstance()
                                    slotCalendar.timeInMillis = studyDay
                                    slotCalendar.set(Calendar.HOUR_OF_DAY, hour)
                                    slotCalendar.set(Calendar.MINUTE, 0)
                                    slotCalendar.set(Calendar.SECOND, 0)
                                    slotCalendar.set(Calendar.MILLISECOND, 0)
                                    val candidate = slotCalendar.timeInMillis
                                    val sessionEnd=candidate+TimeUnit.MINUTES.toMillis(practiceMinutes.toLong())
                                    val collides=plans.any{existing->
                                        val existingDuration=if(existing.generated)practiceMinutes else when(existing.kind){"کلاس"->90;"امتحان"->120;else->60}
                                        val existingEnd=existing.date+TimeUnit.MINUTES.toMillis(existingDuration.toLong())
                                        candidate<existingEnd && existing.date<sessionEnd
                                    }
                                    if(candidate>now+TimeUnit.MINUTES.toMillis(1) && !collides){
                                        val study=PlanItem(UUID.randomUUID().toString(),"جلسه تقویتی "+subject+" · "+sessionNo,subject,"مطالعه",candidate,false,if(manualBoost)"برنامه‌ریزی شخصی" else level,true,practiceMinutes,item.id)
                                        plans=plans+study;scheduleSingle(ctx,study,"جلسه تقویتی "+subject+" · "+practiceMinutes+" دقیقه")
                                        created++;sessionNo++;break
                                    }
                                }
                            }
                        }
                        savePlans()
                    }
                    }
                    showAdd=false
                }
            )
        }
    }
}

@Composable private fun HomeScreen(
    plans:List<PlanItem>,files:List<StudyFile>,notes:Map<String,String>,padding:PaddingValues,
    onToggle:(PlanItem)->Unit,onDelete:(PlanItem)->Unit,onAdd:()->Unit,
    onOpenCourse:(String)->Unit,hasNotebook:(String)->Boolean,onPractice:(PlanItem)->Unit
){
    val today=dayStart(System.currentTimeMillis())
    val visible=plans.filter{!it.generated && it.kind in listOf("کلاس","امتحان") && it.date>=today}.sortedBy{it.date}
    val done=plans.count{it.done && !it.generated}
    val total=plans.count{!it.generated}
    val courses=(plans.map{it.subject}+files.map{it.subject}+notes.keys).filter{it.isNotBlank()}.distinct().sorted()
    var expandedExam by remember{mutableStateOf("")}
    LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Card(colors=CardDefaults.cardColors(containerColor=purple),shape=RoundedCornerShape(26.dp)){
                Column(Modifier.padding(20.dp)){
                    Text("سلام قهرمان! 🌈",color=Color.White,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold)
                    Text("برنامه‌ات رو بچین و با خیال راحت پیش برو.",color=Color.White)
                    Spacer(Modifier.height(14.dp))
                    Text("$done کار انجام‌شده از $total برنامه",color=Color.White)
                    LinearProgressIndicator(progress={if(total==0)0f else done.toFloat()/total},modifier=Modifier.fillMaxWidth().padding(top=8.dp).height(8.dp),color=Color(0xFF8DF0D1),trackColor=Color.White.copy(.25f))
                    Text((if(total==0)0 else done*100/total).toString()+"٪ پیشرفت",color=Color.White,modifier=Modifier.align(Alignment.End))
                }
            }
        }
        item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){StatBox("کلاس و امتحان",visible.size.toString(),Modifier.weight(1f));StatBox("جزوه‌ها",courses.size.toString(),Modifier.weight(1f))}}
        item{Row(verticalAlignment=Alignment.CenterVertically){Text("کلاس‌ها و امتحان‌ها",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=ink,modifier=Modifier.weight(1f));TextButton(onClick=onAdd){Text("افزودن +")}}}
        if(visible.isEmpty())item{EmptyBox("برنامه‌ای برای نمایش نیست 🌿","از دکمهٔ + کلاس یا امتحان جدید اضافه کن.")}
        items(visible,key={it.id}){item->
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                PlanCard(item,onToggle,onDelete,hasNotebook,onOpenCourse,onPractice,onExamClick=if(item.kind=="امتحان")({expandedExam=if(expandedExam==item.id)"" else item.id})else null)
                if(item.kind=="امتحان"){
                    val sessions=plans.filter{it.generated && (it.parentId==item.id || (it.parentId.isBlank() && it.subject==item.subject && it.date<item.date))}.sortedBy{it.date}
                    Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().clickable{expandedExam=if(expandedExam==item.id)"" else item.id}.padding(horizontal=8.dp)){
                        Text("جلسات تقویتی این امتحان · ${sessions.size}",color=purple,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                        Icon(if(expandedExam==item.id)Icons.Default.ExpandLess else Icons.Default.ExpandMore,null,tint=purple)
                    }
                    if(expandedExam==item.id){
                        if(sessions.isEmpty())EmptyBox("جلسه‌ای ثبت نشده","برای این امتحان هنوز جلسه تقویتی ساخته نشده.")
                        sessions.forEach{session->
                            val active=dayStart(session.date)==today
                            PlanCard(session,onToggle,onDelete,hasNotebook,onOpenCourse,onPractice,active=active)
                            if(!active)Text("این جلسه فقط در ${shortDate(session.date)} فعال می‌شود.",color=muted,style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(start=12.dp))
                        }
                    }
                }
            }
        }
        item{Text("جزوه‌های درسی",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=ink)}
        if(courses.isEmpty())item{Text("برای هر درس از بخش جزوه یک جزوه بساز.",color=muted,style=MaterialTheme.typography.bodySmall)}
        items(courses,key={it}){course->
            val hasNote=!notes[course].isNullOrBlank()
            val attachmentCount=files.count{it.subject==course}
            Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(14.dp),modifier=Modifier.fillMaxWidth().clickable{onOpenCourse(course)}){
                Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                    Icon(Icons.Default.MenuBook,null,tint=purple)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)){
                        Text(course,fontWeight=FontWeight.Bold,color=ink)
                        Text((if(hasNote)"متن جزوه ذخیره شده" else "جزوهٔ این درس")+" · "+attachmentCount+" فایل",color=muted,style=MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick={onOpenCourse(course)}){Text("باز کردن")}
                }
            }
        }
    }
}

@Composable private fun CalendarScreen(
    plans:List<PlanItem>,padding:PaddingValues,mode:String,selected:Long,
    onMode:(String)->Unit,onDay:(Long)->Unit,onAdd:()->Unit,
    onToggle:(PlanItem)->Unit,onDelete:(PlanItem)->Unit,
    onOpenCourse:(String)->Unit,hasNotebook:(String)->Boolean,onPractice:(PlanItem)->Unit
){
    val cal=Calendar.getInstance().apply{timeInMillis=selected}
    val start= if(mode=="هفتگی"){
        (cal.clone() as Calendar).apply{firstDayOfWeek=Calendar.SATURDAY;while(get(Calendar.DAY_OF_WEEK)!=Calendar.SATURDAY)add(Calendar.DAY_OF_MONTH,-1)}
    }else{
        (cal.clone() as Calendar).apply{set(Calendar.DAY_OF_MONTH,1);while(get(Calendar.DAY_OF_WEEK)!=Calendar.SATURDAY)add(Calendar.DAY_OF_MONTH,-1)}
    }
    val count=if(mode=="هفتگی")7 else 42
    val days=(0 until count).map{i->(start.clone() as Calendar).apply{add(Calendar.DAY_OF_MONTH,i)}.timeInMillis}
    val selectedItems=plans.filter{dayStart(it.date)==dayStart(selected)}.sortedBy{it.date}
    LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Text("برنامهٔ درسی من 🗓️",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=ink)
            Text("کلاس، امتحان، تکلیف و مرورها در یک تقویم",color=muted)
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()){
                SegmentedButton(mode=="هفتگی",{onMode("هفتگی")},shape=SegmentedButtonDefaults.itemShape(0,2)){Text("هفتگی")}
                SegmentedButton(mode=="ماهانه",{onMode("ماهانه")},shape=SegmentedButtonDefaults.itemShape(1,2)){Text("ماهانه")}
            }
        }
        item{
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
                Text(monthTitle(selected),fontWeight=FontWeight.Bold,color=ink)
                Row{IconButton(onClick={onDay(addDays(selected,if(mode=="هفتگی")-7 else -30))}){Icon(Icons.Default.ChevronRight,"قبلی")};IconButton(onClick={onDay(addDays(selected,if(mode=="هفتگی")7 else 30))}){Icon(Icons.Default.ChevronLeft,"بعدی")}}
            }
        }
        item{
            Row(Modifier.fillMaxWidth()){
                listOf("ش","ی","د","س","چ","پ","ج").forEach{Text(it,Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=muted,fontWeight=FontWeight.Bold)}
            }
        }
        item{
            LazyVerticalGrid(columns=GridCells.Fixed(7),modifier=Modifier.fillMaxWidth().height(if(mode=="هفتگی")66.dp else 270.dp),userScrollEnabled=false){
                gridItems(days){day->
                    val d=dayStart(day);val dayPlans=plans.filter{dayStart(it.date)==d};val countDay=dayPlans.size;val chosen=d==dayStart(selected);val past=d<dayStart(System.currentTimeMillis())
                    Column(Modifier.padding(2.dp).background(if(chosen)purple else Color.White.copy(alpha=if(past)0.5f else 1f),RoundedCornerShape(10.dp)).clickable{onDay(d)}.padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        Text(Calendar.getInstance().apply{timeInMillis=day}.get(Calendar.DAY_OF_MONTH).toString(),color=if(chosen)Color.White else ink.copy(alpha=if(past)0.45f else 1f),fontWeight=if(chosen)FontWeight.Bold else FontWeight.Normal)
                        Row(horizontalArrangement=Arrangement.spacedBy(2.dp)){dayPlans.take(3).forEach{p->Box(Modifier.size(5.dp).background(if(chosen)Color.White else when(p.kind){"کلاس"->Color(0xFF3788D8);"امتحان"->Color(0xFF9A63D7);"تکلیف"->orange;else->teal}.copy(alpha=if(p.done||past)0.3f else 1f),CircleShape))}}
                    }
                }
            }
        }
        item{
            Row(verticalAlignment=Alignment.CenterVertically){Text("برنامه‌های "+shortDate(selected),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.ExtraBold,color=ink,modifier=Modifier.weight(1f));TextButton(onClick=onAdd){Icon(Icons.Default.Add,null);Text("افزودن")}}
        }
        item{Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){Text("● کلاس",color=Color(0xFF3788D8),style=MaterialTheme.typography.labelSmall);Text("● تکلیف",color=orange,style=MaterialTheme.typography.labelSmall);Text("● امتحان",color=Color(0xFF9A63D7),style=MaterialTheme.typography.labelSmall)}}
        if(selectedItems.isEmpty())item{EmptyBox("این روز برنامه‌ای نداری","برای این روز کلاس، امتحان یا تکلیف اضافه کن.")}
        items(selectedItems,key={it.id}){PlanCard(it,onToggle,onDelete,hasNotebook,onOpenCourse,onPractice)}
    }
}

@Composable private fun PlanCard(item:PlanItem,onToggle:(PlanItem)->Unit,onDelete:(PlanItem)->Unit,hasNotebook:(String)->Boolean,onOpenCourse:(String)->Unit,onPractice:(PlanItem)->Unit,active:Boolean=true,onExamClick:(()->Unit)?=null){
    val color=when(item.kind){"کلاس"->Color(0xFF3788D8);"امتحان"->Color(0xFF9A63D7);"تکلیف"->orange;else->teal}
    Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(17.dp),modifier=Modifier.then(if(item.kind=="امتحان"&&onExamClick!=null)Modifier.clickable{onExamClick()}else Modifier)){
        Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically){
            Checkbox(item.done,{onToggle(item)},enabled=active,colors=CheckboxDefaults.colors(checkedColor=teal))
            Column(Modifier.weight(1f)){
                Row(verticalAlignment=Alignment.CenterVertically){Text(item.title,fontWeight=FontWeight.Bold,color=ink);if(item.generated)Text(" · تقویتی",color=teal,style=MaterialTheme.typography.labelSmall)}
                Text(item.subject.ifBlank{"بدون درس مشخص"}+" · "+item.kind,color=color,style=MaterialTheme.typography.labelSmall)
                Text(shortDate(item.date)+" · "+timeText(item.date),color=muted,style=MaterialTheme.typography.labelSmall)
                if(item.kind=="کلاس")Text(if(item.done)"حضور: شرکت کرده ✓" else "حضور: ثبت نشده / غیبت",color=if(item.done)teal else muted,style=MaterialTheme.typography.labelSmall)
                if(item.kind=="امتحان")Text("سطح درس: "+item.level,color=if(item.level=="ضعیف")Color(0xFFD65B5B)else muted,style=MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally){
                if(item.kind=="کلاس")TextButton(onClick={onOpenCourse(item.subject)}){Text(if(hasNotebook(item.subject))"رفتن به جزوه" else "جزوه این درس رو بساز")}
                if(item.generated)TextButton(onClick={onPractice(item)},enabled=active){Text("بریم تمرین؟",color=teal)}
                IconButton(onClick={onDelete(item)}){Icon(Icons.Default.DeleteOutline,"حذف",tint=muted)}
            }
        }
    }
}

@Composable private fun CoursesScreen(
    files:List<StudyFile>,plans:List<PlanItem>,notes:Map<String,String>,padding:PaddingValues,
    onOpenCourse:(String)->Unit
){
    val subjects=(plans.map{it.subject}+files.map{it.subject}+notes.keys).filter{it.isNotBlank()}.distinct().sorted()
    LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Text("جزوه‌های من 📚",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=ink)
            Text("هر درس اتاق مخصوص خودش را دارد؛ نوشته‌ها، عکس‌ها و فایل‌ها کنار هم می‌مانند.",color=muted)
        }
        if(subjects.isEmpty())item{EmptyBox("هنوز درسی اضافه نکردی","اول از تقویم یک برنامه با نام درس بساز؛ بعد از اینجا وارد جزوهٔ همان درس شو.")}
        items(subjects,key={it}){course->
            val attachmentCount=files.count{it.subject==course}
            val hasNote=notes[course].orEmpty().isNotBlank()
            Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){
                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(52.dp).background(Color(0xFFECEBFF),RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
                        Icon(Icons.Default.MenuBook,null,tint=purple,modifier=Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)){
                        Text(course,fontWeight=FontWeight.ExtraBold,color=ink,style=MaterialTheme.typography.titleMedium)
                        Text((if(hasNote||attachmentCount>0)"جزوه و پیوست‌های این درس" else "برای ساخت جزوهٔ این درس لمس کن")+" · "+attachmentCount+" پیوست",color=muted,style=MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick={onOpenCourse(course)}){Text(if(hasNote||attachmentCount>0)"باز کردن جزوه" else "ساخت جزوه")}
                }
            }
        }
    }
}

@Composable private fun CourseNotebookScreen(
    course:String,files:List<StudyFile>,noteText:String,padding:PaddingValues,
    onBack:()->Unit,onNoteChange:(String)->Unit,onAddAttachment:()->Unit,
    onOpenFile:(StudyFile)->Unit,onDeleteFile:(StudyFile)->Unit
){
    val courseFiles=files.filter{it.subject==course}
    LazyColumn(Modifier.fillMaxSize().padding(padding),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Row(verticalAlignment=Alignment.CenterVertically){
                IconButton(onClick=onBack){Icon(Icons.Default.ArrowForward,null,tint=purple)}
                Column(Modifier.weight(1f)){
                    Text(course,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=ink)
                    Text("فضای اختصاصی این درس",color=muted,style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        item{
            Card(colors=CardDefaults.cardColors(containerColor=Color(0xFFECEBFF)),shape=RoundedCornerShape(20.dp)){
                Column(Modifier.fillMaxWidth().padding(16.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Default.EditNote,null,tint=purple,modifier=Modifier.size(26.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("جزوهٔ تایپی",fontWeight=FontWeight.ExtraBold,color=ink,style=MaterialTheme.typography.titleMedium)
                    }
                    Text("هر چیزی از این درس لازم داری اینجا بنویس؛ متن به‌صورت خودکار روی گوشی ذخیره می‌شود.",color=muted,style=MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(value=noteText,onValueChange=onNoteChange,modifier=Modifier.fillMaxWidth(),minLines=9,placeholder={Text("عنوان مبحث، نکته‌های مهم، فرمول‌ها و خلاصهٔ درس را اینجا تایپ کن...")},shape=RoundedCornerShape(14.dp))
                    Text(if(noteText.isBlank())"هنوز چیزی ننوشتی" else noteText.length.toString()+" نویسه ذخیره‌شده",color=teal,style=MaterialTheme.typography.labelSmall,modifier=Modifier.align(Alignment.End))
                }
            }
        }
        item{
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("فایل‌ها و عکس‌های درس",fontWeight=FontWeight.ExtraBold,color=ink,style=MaterialTheme.typography.titleMedium)
                    Text("PDF، تصویر جزوه، اسلاید و فایل‌های مرتبط",color=muted,style=MaterialTheme.typography.labelSmall)
                }
                Button(onClick=onAddAttachment,shape=RoundedCornerShape(12.dp)){Icon(Icons.Default.Add,null);Text("افزودن")}
            }
        }
        if(courseFiles.isEmpty())item{EmptyBox("هنوز پیوستی نداری","از دکمهٔ افزودن برای انتخاب عکس یا فایل از گوشی استفاده کن.")}
        items(courseFiles,key={it.id}){file->
            Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(16.dp)){
                Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                    Icon(Icons.Default.InsertDriveFile,null,tint=purple,modifier=Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f).clickable{onOpenFile(file)}){
                        Text(file.name,fontWeight=FontWeight.Bold,color=ink,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(file.topic.ifBlank{"پیوست درس"}+" · برای باز کردن لمس کن",color=muted,style=MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick={onDeleteFile(file)}){Icon(Icons.Default.DeleteOutline,"حذف",tint=muted)}
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun FocusScreen(
    padding:PaddingValues,seconds:Int,running:Boolean,sessions:Int,plans:List<PlanItem>,
    focusMinutes:Int,breakMinutes:Int,isBreak:Boolean,target:String,
    onTarget:(String)->Unit,onFocusMinutes:(Int)->Unit,onBreakMinutes:(Int)->Unit,
    onToggle:()->Unit,onReset:()->Unit,onFinish:()->Unit,onResetSessions:()->Unit
){
    var expanded by remember{mutableStateOf(false)}
    val today=dayStart(System.currentTimeMillis())
    val todaysTasks=plans.filter{it.generated && !it.done && dayStart(it.date)==today}.sortedBy{it.date}
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Text("تمرین 🧠",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=ink)
        Text("در این بخش فقط جلسه‌های تقویتی امروز نمایش داده می‌شوند.",color=muted)
        ExposedDropdownMenuBox(expanded=expanded,onExpandedChange={expanded=!expanded}){
            OutlinedTextField(value=target,onValueChange={},readOnly=true,label={Text("انتخاب جلسه تقویتی امروز")},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(expanded)},modifier=Modifier.menuAnchor().fillMaxWidth())
            ExposedDropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
                DropdownMenuItem(text={Text("تمرین آزاد · بدون موضوع")},onClick={onTarget("");onFocusMinutes(25);expanded=false})
                todaysTasks.forEach{p->
                    DropdownMenuItem(text={Text(p.subject+" · "+p.title+" · "+p.durationMinutes+" دقیقه")},onClick={
                        onTarget(p.subject+" · "+p.title)
                        onFocusMinutes(p.durationMinutes.coerceAtLeast(5))
                        expanded=false
                    })
                }
            }
        }
        if(todaysTasks.isEmpty())Text("امروز جلسه تقویتی برنامه‌ریزی‌شده‌ای نداری؛ می‌توانی تمرین آزاد انجام بدهی.",color=muted,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(8.dp))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
            Text("مدت تمرین:")
            IconButton(onClick={onFocusMinutes((focusMinutes-5).coerceAtLeast(5))}){Icon(Icons.Default.Remove,null)}
            Text("$focusMinutes دقیقه",fontWeight=FontWeight.Bold)
            IconButton(onClick={onFocusMinutes((focusMinutes+5).coerceAtMost(180))}){Icon(Icons.Default.Add,null)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
            Text("استراحت:")
            IconButton(onClick={onBreakMinutes((breakMinutes-1).coerceAtLeast(1))}){Icon(Icons.Default.Remove,null)}
            Text("$breakMinutes دقیقه",fontWeight=FontWeight.Bold)
            IconButton(onClick={onBreakMinutes((breakMinutes+1).coerceAtMost(60))}){Icon(Icons.Default.Add,null)}
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.size(220.dp).background(Color.White,CircleShape),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.SelfImprovement,null,tint=teal,modifier=Modifier.size(32.dp));Text(String.format(Locale.US,"%02d:%02d",seconds/60,seconds%60),style=MaterialTheme.typography.displayLarge,fontWeight=FontWeight.ExtraBold,color=purple);Text(if(isBreak)"زمان استراحت" else "زمان تمرین",color=muted)}}
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Button(onClick=onToggle){Text(if(running)"مکث" else "شروع")};OutlinedButton(onClick=onReset){Text("صفر کردن تایمر")};OutlinedButton(onClick=onFinish){Text("پایان نوبت")}}
        Text("🔥 $sessions جلسه تمرین تا الان",color=purple,fontWeight=FontWeight.Bold,modifier=Modifier.padding(8.dp))
        TextButton(onClick=onResetSessions){Text("صفر کردن شمارندهٔ جلسات")}
        Text("پایان هر نوبت به پیشرفت جلسات تمرین اضافه می‌شود.",color=muted,style=MaterialTheme.typography.labelSmall)
    }
}

@Composable private fun PlanDialog(availableCourses:List<String>,dismiss:()->Unit,onSave:(String,String,String,Long,String,Long,Boolean,Int,Int,String,List<Int>)->Unit){
    val c=LocalContext.current
    var title by remember{mutableStateOf("")}
    var subject by remember{mutableStateOf("")}
    var kind by remember{mutableStateOf("کلاس")}
    var level by remember{mutableStateOf("متوسط")}
    var repeatUntil by remember{mutableLongStateOf(System.currentTimeMillis()+TimeUnit.DAYS.toMillis(180))}
    var date by remember{mutableLongStateOf(Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,9);set(Calendar.MINUTE,0)}.timeInMillis)}
    var courseMenuExpanded by remember{mutableStateOf(false)}
    var manualBoost by remember{mutableStateOf(false)}
    var practiceMinutes by remember{mutableIntStateOf(45)}
    var boostFrequency by remember{mutableIntStateOf(3)}
    var boostPeriod by remember{mutableStateOf("هفته")}
    val selectedDays=remember{mutableStateListOf<Int>()}
    val dayOptions=listOf(Calendar.SATURDAY to "شنبه",Calendar.SUNDAY to "یکشنبه",Calendar.MONDAY to "دوشنبه",Calendar.TUESDAY to "سه‌شنبه",Calendar.WEDNESDAY to "چهارشنبه",Calendar.THURSDAY to "پنجشنبه",Calendar.FRIDAY to "جمعه")
    AlertDialog(onDismissRequest=dismiss,title={Text("افزودن به برنامه 📅")},text={
        Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text("نوع برنامه",fontWeight=FontWeight.Bold,color=ink)
            Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("کلاس","امتحان","تکلیف").forEach{k->FilterChip(selected=kind==k,onClick={kind=k},label={Text(k)})}}
            if(kind!="کلاس")OutlinedTextField(title,{title=it},label={Text("عنوان")},singleLine=true)
            ExposedDropdownMenuBox(expanded=courseMenuExpanded,onExpandedChange={courseMenuExpanded=it}){
                OutlinedTextField(value=subject,onValueChange={subject=it;courseMenuExpanded=true},label={Text("نام درس")},singleLine=true,trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(courseMenuExpanded)},modifier=Modifier.menuAnchor().fillMaxWidth())
                ExposedDropdownMenu(expanded=courseMenuExpanded,onDismissRequest={courseMenuExpanded=false}){
                    availableCourses.filter{subject.isBlank()||it.contains(subject,ignoreCase=true)}.forEach{course->DropdownMenuItem(text={Text(course)},onClick={subject=course;courseMenuExpanded=false})}
                }
            }
            if(kind=="کلاس"){
                Text("این کلاس چه روزهایی برگزار می‌شود؟",fontWeight=FontWeight.Bold,color=ink)
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)){dayOptions.chunked(4).forEach{rowDays->Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){rowDays.forEach{(day,label)->FilterChip(selected=day in selectedDays,onClick={if(day in selectedDays)selectedDays.remove(day)else selectedDays.add(day)},label={Text(label)})}}}}
                OutlinedButton(onClick={val cal=Calendar.getInstance().apply{timeInMillis=repeatUntil};DatePickerDialog(c,{_,y,m,d->cal.set(y,m,d);repeatUntil=cal.timeInMillis},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()},modifier=Modifier.fillMaxWidth()){Text("تا چه تاریخی این کلاس رو داری؟ · "+shortDate(repeatUntil))}
                Text("ساعت برگزاری کلاس",fontWeight=FontWeight.Bold,color=ink)
            }else{
                OutlinedButton(onClick={val cal=Calendar.getInstance().apply{timeInMillis=date};DatePickerDialog(c,{_,y,m,d->cal.set(y,m,d);date=cal.timeInMillis},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.CalendarMonth,null);Text(shortDate(date))}
            }
            OutlinedButton(onClick={val cal=Calendar.getInstance().apply{timeInMillis=date};TimePickerDialog(c,{_,h,m->cal.set(Calendar.HOUR_OF_DAY,h);cal.set(Calendar.MINUTE,m);date=cal.timeInMillis},cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),true).show()},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Schedule,null);Text(timeText(date))}
            if(kind=="امتحان"){
                Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=manualBoost,onCheckedChange={manualBoost=it});Text("خودم برنامهٔ جلسات تقویتی را تعیین می‌کنم",fontWeight=FontWeight.Bold,color=ink)}
                if(!manualBoost){
                    Text("سطح فعلی‌ات در این درس چطوره؟",fontWeight=FontWeight.Bold,color=ink)
                    Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf("ضعیف","متوسط","خوب").forEach{v->FilterChip(selected=level==v,onClick={level=v},label={Text(v)})}}
                    Text("بر اساس سطح درس، تعداد جلسات پیشنهادی تنظیم می‌شود.",color=teal,style=MaterialTheme.typography.bodySmall)
                }else Text("تعداد جلسات را خودت مشخص کن.",color=muted,style=MaterialTheme.typography.bodySmall)
                Text("مدت هر جلسهٔ تمرین",fontWeight=FontWeight.Bold,color=ink)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    IconButton(onClick={practiceMinutes=(practiceMinutes-15).coerceAtLeast(15)}){Icon(Icons.Default.Remove,null)}
                    Text("$practiceMinutes دقیقه",fontWeight=FontWeight.Bold)
                    IconButton(onClick={practiceMinutes=(practiceMinutes+15).coerceAtMost(180)}){Icon(Icons.Default.Add,null)}
                }
                if(manualBoost){
                    Text("تعداد جلسات در هر بازه",fontWeight=FontWeight.Bold,color=ink)
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        IconButton(onClick={boostFrequency=(boostFrequency-1).coerceAtLeast(1)}){Icon(Icons.Default.Remove,null)}
                        Text("$boostFrequency جلسه",fontWeight=FontWeight.Bold)
                        IconButton(onClick={boostFrequency=(boostFrequency+1).coerceAtMost(if(boostPeriod=="هفته")7 else 30)}){Icon(Icons.Default.Add,null)}
                        FilterChip(selected=boostPeriod=="هفته",onClick={boostPeriod="هفته";boostFrequency=boostFrequency.coerceAtMost(7)},label={Text("در هفته")})
                        FilterChip(selected=boostPeriod=="ماه",onClick={boostPeriod="ماه";boostFrequency=boostFrequency.coerceAtMost(30)},label={Text("در ماه")})
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick={if(subject.isNotBlank()&&((kind=="کلاس"&&selectedDays.isNotEmpty())||(kind!="کلاس"&&title.isNotBlank())))onSave(title.trim(),subject.trim(),kind,date,level,repeatUntil,manualBoost,practiceMinutes,boostFrequency,boostPeriod,selectedDays.toList())}){Text("ذخیره")}},dismissButton={TextButton(onClick=dismiss){Text("انصراف")}})
}

@Composable private fun FileInfoDialog(dismiss:()->Unit,onChoose:(String,String)->Unit){
    var subject by remember{mutableStateOf("")}
    var topic by remember{mutableStateOf("")}
    AlertDialog(onDismissRequest=dismiss,title={Text("افزودن فایل به درس")},text={Column{Text("اول درس و موضوع جزوه را مشخص کن؛ سپس فایل یا عکس را انتخاب کن.");OutlinedTextField(subject,{subject=it},label={Text("نام درس")},singleLine=true);OutlinedTextField(topic,{topic=it},label={Text("موضوع / فصل / جلسه")},singleLine=true)}},confirmButton={TextButton(onClick={onChoose(subject,topic)}){Text("انتخاب فایل")}},dismissButton={TextButton(onClick=dismiss){Text("انصراف")}})
}

@Composable private fun StatBox(label:String,value:String,modifier:Modifier){Card(modifier,colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(16.dp)){Column(Modifier.padding(10.dp).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.AutoGraph,null,tint=purple);Text(value,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=ink);Text(label,style=MaterialTheme.typography.labelSmall,color=muted)}}}
@Composable private fun EmptyBox(title:String,sub:String){Card(colors=CardDefaults.cardColors(containerColor=Color.White),shape=RoundedCornerShape(20.dp)){Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.AutoAwesome,null,tint=purple,modifier=Modifier.size(32.dp));Text(title,fontWeight=FontWeight.Bold,color=ink);Text(sub,color=muted,style=MaterialTheme.typography.bodySmall)}}}

private fun dayStart(t:Long):Long=Calendar.getInstance().apply{timeInMillis=t;set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
private fun addDays(t:Long,n:Int)=Calendar.getInstance().apply{timeInMillis=t;add(Calendar.DAY_OF_MONTH,n)}.timeInMillis
private fun shortDate(t:Long)=SimpleDateFormat("yyyy/MM/dd",Locale("fa")).format(Date(t))
private fun monthTitle(t:Long)=SimpleDateFormat("MMMM yyyy",Locale("fa")).format(Date(t))
private fun timeText(t:Long)=SimpleDateFormat("HH:mm",Locale.US).format(Date(t))

private fun scheduleSingle(ctx:android.content.Context,item:PlanItem,message:String){
    val delay=(item.date-System.currentTimeMillis()).coerceAtLeast(0)
    val data=Data.Builder().putString("title",item.title).putString("subject",item.subject).putString("message",message).build()
    val req=OneTimeWorkRequestBuilder<ReminderWorker>().setInputData(data).setInitialDelay(delay,TimeUnit.MILLISECONDS).build()
    WorkManager.getInstance(ctx).enqueueUniqueWork("darsyar-"+item.id,ExistingWorkPolicy.REPLACE,req)
}
private fun scheduleReminders(ctx:android.content.Context,item:PlanItem){
    val now=System.currentTimeMillis()
    val offsets=when(item.kind){"امتحان"->listOf(7L,3L,1L);"تکلیف"->listOf(2L,1L,0L);else->listOf(0L)}
    offsets.forEachIndexed{index,days->
        val target=if(item.kind=="تکلیف"&&days==0L)item.date-TimeUnit.HOURS.toMillis(3) else item.date-TimeUnit.DAYS.toMillis(days)
        if(target>now+TimeUnit.MINUTES.toMillis(1)){
            val message=when(item.kind){"امتحان"->"یادآوری مطالعه: "+item.subject+" · "+listOf("یک هفته مانده","سه روز مانده","فردا امتحان داری")[index.coerceAtMost(2)];"تکلیف"->"برای انجام تکلیف "+item.title+" فرصت را از دست نده";else->"یادآوری برنامهٔ کلاسی"}
            val data=Data.Builder().putString("title",item.title).putString("subject",item.subject).putString("message",message).build()
            val req=OneTimeWorkRequestBuilder<ReminderWorker>().setInputData(data).setInitialDelay(target-now,TimeUnit.MILLISECONDS).build()
            WorkManager.getInstance(ctx).enqueueUniqueWork("darsyar-"+item.id+"-"+index,ExistingWorkPolicy.REPLACE,req)
        }
    }
}