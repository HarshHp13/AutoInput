package com.tasker.autoinput.event.service.getEvent

import com.tasker.autoinput.IGetEventService
import java.io.IOException
import java.net.Socket

class GetEventService : IGetEventService.Stub(), Runnable {
    private val builder = ProcessBuilder()
    private var isServiceRunning = true
    private var port = 0
    private var errCount = 0

    override fun destroy() {
        isServiceRunning = false
    }

    override fun getEvent(port: Int) {
        this.port = port
        Thread(this).start()
    }

    /**
     * @noinspection BusyWait
     */
    override fun run() {
        while (isServiceRunning) {
            try {
                Socket("::1", port).use { socket ->
                    val cmdline = arrayOf<String?>("getevent", "-lt")
                    val `in` = builder.command(*cmdline).start().inputStream
                    val out = socket.getOutputStream()

                    var ch: Int
                    while (isServiceRunning) {
                        ch = `in`.read()
                        if (ch == -1) {
                            Thread.sleep(1)
                        } else {
                            out.write(ch)
                        }
                    }
                }
            } catch (ignored: IOException) {
                try {
                    Thread.sleep(1000)
                } catch (ignored1: InterruptedException) {
                }
                errCount++
                if (errCount > 15) {
                    isServiceRunning = false
                }
            } catch (ignored: InterruptedException) {
                try {
                    Thread.sleep(1000)
                } catch (ignored1: InterruptedException) {
                }
                errCount++
                if (errCount > 15) {
                    isServiceRunning = false
                }
            }
        }
    }
}