package com.tasker.autoinput.event.service.getEvent

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.app.NotificationCompat
import com.tasker.autoinput.IGetEventService
import com.tasker.autoinput.R
import com.tasker.autoinput.event.GestureBroadcast
import rikka.shizuku.Shizuku
import rikka.shizuku.Shizuku.OnRequestPermissionResultListener
import rikka.shizuku.Shizuku.UserServiceArgs
import rikka.shizuku.ShizukuProvider
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.ServerSocket

class ListenToGesturesService : Service(), Runnable, OnRequestPermissionResultListener,
    ServiceConnection {
    private var shizukuIntent: Intent? = null
    private var isRunning = false
    private var permissionIsGranted = false
    private var mUserServiceArgs: UserServiceArgs? = null
    private val port = 34567

    private var gestureDetector: GestureDetector? = null
    private val builder = ProcessBuilder()

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "GestureListenerChannel"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("ListenToGesturesService", "Service created")

        createNotificationChannel()
        gestureDetector = GestureDetector(this)

        shizukuIntent =
            packageManager.getLaunchIntentForPackage(ShizukuProvider.MANAGER_APPLICATION_ID)
        mUserServiceArgs =
            UserServiceArgs(ComponentName(packageName, GetEventService::class.java.name))
                .daemon(false)
                .debuggable(false)
                .processNameSuffix("lalaki_getevent")
                .version(1)
        requestPermission()
        setupBind()
    }

    fun requestPermission(){
        if (shizukuIntent != null && Shizuku.pingBinder()) {
            permissionIsGranted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            if (permissionIsGranted) {
                Shizuku.removeRequestPermissionResultListener(this)
            } else {
                Shizuku.addRequestPermissionResultListener(this)
                Shizuku.requestPermission(0)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        startForeground(NOTIFICATION_ID, notification)
        return START_STICKY
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Gesture Listener")
            .setContentText("Listening for gestures.")
            .setSmallIcon(R.mipmap.ic_launcher) // Replace with your app's icon
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Gesture Listener Channel",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
        permissionIsGranted = grantResult == 0
    }

    fun setupBind() {
        Log.d("Gesture", "Setup Bind Called $isRunning $permissionIsGranted")
        if (isRunning) {
            return
        }
        if (!permissionIsGranted) return
        isRunning = true
        bindService()
    }

    private fun bindService() {
        Thread(this).start() // Socket服务端
        try {
            Shizuku.unbindUserService(mUserServiceArgs!!, this, true)
        } catch (e: Exception) {
            Log.w("Gesture", "No existing service to unbind: ${e.message}")
        }
        Shizuku.bindUserService(mUserServiceArgs!!, this)
    }

    override fun run() {
        Log.d("Gesture", "Run Called")
        try {
            ServerSocket(port).use { server ->
                while (isRunning) {
                    Log.d("Gesture", "Waiting for connection...")
                    val br = BufferedReader(InputStreamReader(server.accept().getInputStream()))
                    Log.d("Gesture", "Client connected")
                    val sb = StringBuilder()
                    br.lineSequence().forEach { line ->
                        // detect gestures
                        val gesture = gestureDetector?.processLine(line)
                        if (gesture != null) {
                            Log.e("Gesture","🎯 Detected gesture: $gesture")

                            sendBroadcast(Intent("com.tasker.autoinput.GESTURE_DETECTED").apply {
                                putExtra("gesture", gesture)
                            })

                        }
                    }
                }
            }
        } catch (ignored: IOException) {
            Log.d("Gesture", "Run Called $ignored")
        }
    }

    override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
        if (service != null && service.pingBinder()) {
            val iUserService = IGetEventService.Stub.asInterface(service)
            // getevent 进程
            try {
                iUserService.getEvent(port)
            } catch (ignored: RemoteException) {
            }
        }
    }

    override fun onBind(p0: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        Shizuku.unbindUserService(mUserServiceArgs!!, this, true)
        super.onDestroy()
    }

    override fun onServiceDisconnected(name: ComponentName?) {
        isRunning = false
    }
}