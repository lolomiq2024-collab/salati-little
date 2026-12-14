package com.salatilittle.app

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** فيديو الدرس: يبدأ تلقائيًا ويحافظ على أبعاده (16:9) في الوضعين الطولي والعرضي. */
@Composable
fun LessonVideo(@RawRes videoId: Int, onClose: () -> Unit) {
    var video by remember { mutableStateOf<VideoView?>(null) }
    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }

    fun pause() {
        video?.let { if (it.isPlaying) position = it.currentPosition; it.pause() }
        playing = false
    }

    BackHandler { onClose() }
    // داخل شاشة التطبيق وليس في نافذة منبثقة: كانت النافذة أطول من الشاشة فتختفي الأزرار.
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { pause() }
    Column(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } } // يمنع وصول اللمس إلى ما خلف الفيديو
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // المساحة المتبقية فوق الأزرار، فلا يغطيها الفيديو على الشاشات العرضية.
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.aspectRatio(16f / 9f),
                factory = { context ->
                    VideoView(context).apply {
                        keepScreenOn = true
                        setVideoURI(Uri.parse("android.resource://${context.packageName}/$videoId"))
                        // يُستدعى من جديد بعد العودة إلى التطبيق، فنكمل من الموضع نفسه.
                        setOnPreparedListener {
                            seekTo(position)
                            if (playing) start()
                        }
                        setOnCompletionListener { playing = false; position = 0 }
                        setOnErrorListener { _, _, _ -> failed = true; playing = false; true }
                        video = this
                    }
                },
                onRelease = { it.stopPlayback(); video = null }
            )
            if (failed) Text("تعذّر تشغيل الفيديو على هذا الجهاز.", color = Color.White)
        }
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                if (playing) pause() else { video?.let { it.seekTo(position); it.start() }; playing = true }
            }, enabled = !failed) { Text(if (playing) "إيقاف مؤقت" else "تشغيل") }
            Button(onClick = onClose) { Text("إغلاق ومتابعة الخطوات") }
        }
    }
}
