// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.TextureView
import com.badlogic.gdx.backends.android.AndroidGL20
import com.badlogic.gdx.graphics.GL20
import java.util.concurrent.atomic.AtomicBoolean

/** One EGL context per TextureView. No global Gdx state or Activity/surface reparenting. */
internal interface GdxFrameRenderer {
    fun create(gl:GL20)
    fun draw(gl:GL20,width:Int,height:Int):Long
    fun dispose(gl:GL20)
}

/** Board and result surfaces can coexist; terminate the shared EGL display only
 * after the final context is released. Access is serialized across render threads. */
private object EglDisplayLease {
    private var display=EGL14.EGL_NO_DISPLAY
    private var users=0
    @Synchronized fun acquire():EGLDisplay{
        if(users==0){
            val candidate=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            check(candidate!=EGL14.EGL_NO_DISPLAY)
            check(EGL14.eglInitialize(candidate,IntArray(1),0,IntArray(1),0))
            display=candidate
        }
        users++
        return display
    }
    @Synchronized fun release(){
        check(users>0)
        if(--users==0){EGL14.eglTerminate(display);display=EGL14.EGL_NO_DISPLAY}
    }
}

internal class GdxTextureView(context:Context,private val factory:()->GdxFrameRenderer,
    private val acceptFrame:(Long)->Boolean={true},
    private val frame:(Long?)->Unit):TextureView(context),TextureView.SurfaceTextureListener {
    private val ui=Handler(Looper.getMainLooper())
    private var active:Session?=null

    init {
        isOpaque=false
        isClickable=false
        isFocusable=false
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO
        surfaceTextureListener=this
    }

    fun requestFrame(hideUntilReady:Boolean=false){
        if(hideUntilReady)publish(null)
        active?.request()
    }

    private fun publish(value:Long?){
        // Hide stale GPU content while the Canvas fallback is active.
        val accepted=value?.takeIf(acceptFrame)
        alpha=if(accepted==null)0f else 1f
        frame(accepted)
    }

    override fun onSurfaceTextureAvailable(surface:SurfaceTexture,width:Int,height:Int){
        val session=Session(surface,width,height)
        active=session
        publish(null)
        session.worker.post{session.start()}
    }
    override fun onSurfaceTextureSizeChanged(surface:SurfaceTexture,width:Int,height:Int){
        val session=active?:return
        if(session.texture!==surface)return
        publish(null)
        session.width=width;session.height=height
        session.request()
    }
    override fun onSurfaceTextureDestroyed(surface:SurfaceTexture):Boolean{
        val session=active
        if(session==null||session.texture!==surface)return true
        active=null
        publish(null)
        session.close()
        // EGL must finish using the SurfaceTexture before it is released.
        return false
    }
    override fun onSurfaceTextureUpdated(surface:SurfaceTexture)=Unit

    private inner class Session(val texture:SurfaceTexture,@Volatile var width:Int,@Volatile var height:Int){
        private val thread=HandlerThread("FOSS-Ludo-GL").apply{start()}
        val worker=Handler(thread.looper)
        private val queued=AtomicBoolean(false)
        private val closed=AtomicBoolean(false)
        @Volatile private var failed=false
        private val gl:GL20=AndroidGL20()
        private var renderer:GdxFrameRenderer?=null
        private var display:EGLDisplay=EGL14.EGL_NO_DISPLAY
        private var context:EGLContext=EGL14.EGL_NO_CONTEXT
        private var surface:EGLSurface=EGL14.EGL_NO_SURFACE

        fun start(){
            if(closed.get())return
            try{
                display=EglDisplayLease.acquire()
                check(EGL14.eglBindAPI(EGL14.EGL_OPENGL_ES_API))
                val attributes=intArrayOf(EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,
                    EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,4,
                    EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,EGL14.EGL_NONE)
                val configs=arrayOfNulls<EGLConfig>(1);val count=IntArray(1)
                check(EGL14.eglChooseConfig(display,attributes,0,configs,0,1,count,0)&&count[0]>0)
                val config=checkNotNull(configs[0])
                context=EGL14.eglCreateContext(display,config,EGL14.EGL_NO_CONTEXT,
                    intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE),0)
                check(context!=EGL14.EGL_NO_CONTEXT)
                surface=EGL14.eglCreateWindowSurface(display,config,texture,intArrayOf(EGL14.EGL_NONE),0)
                check(surface!=EGL14.EGL_NO_SURFACE)
                check(EGL14.eglMakeCurrent(display,surface,surface,context))
                renderer=factory()
                checkNotNull(renderer).create(gl)
                request()
            }catch(e:RuntimeException){fail(e)}
            catch(e:LinkageError){fail(e)}
        }
        fun request(){
            if(closed.get()||failed||!queued.compareAndSet(false,true))return
            worker.post{
                queued.set(false)
                if(closed.get()||failed)return@post
                val target=renderer?:return@post
                val w=width;val h=height
                if(w<=0||h<=0)return@post
                try{
                    val version=target.draw(gl,w,h)
                    check(EGL14.eglSwapBuffers(display,surface))
                    ui.post{if(active===this&&!failed&&!closed.get()&&width==w&&height==h)publish(version)}
                }catch(e:RuntimeException){fail(e)}
                catch(e:LinkageError){fail(e)}
            }
        }
        private fun fail(error:Throwable){
            failed=true
            Log.w("FossLudoGL","OpenGL unavailable; using Canvas",error)
            cleanup()
            ui.post{if(active===this)publish(null)}
        }
        fun close(){
            if(!closed.compareAndSet(false,true))return
            worker.post{
                try{cleanup()}finally{texture.release();thread.quitSafely()}
            }
        }
        private fun cleanup(){
            try{renderer?.dispose(gl)}catch(e:RuntimeException){Log.w("FossLudoGL","GL cleanup",e)}
            catch(e:LinkageError){Log.w("FossLudoGL","GL cleanup",e)}
            finally{
                renderer=null
                if(display!=EGL14.EGL_NO_DISPLAY){
                    EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT)
                    if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface)
                    if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context)
                    EglDisplayLease.release()
                }
                EGL14.eglReleaseThread()
                display=EGL14.EGL_NO_DISPLAY;surface=EGL14.EGL_NO_SURFACE;context=EGL14.EGL_NO_CONTEXT
            }
        }
    }
}
