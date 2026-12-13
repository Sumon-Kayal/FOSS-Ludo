// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.content.Context
import android.graphics.Color
import android.widget.FrameLayout
import com.badlogic.gdx.graphics.GL20
import kotlin.math.cos
import kotlin.math.sin

/** Finite, batched OpenGL celebration; native trophy and accessibility remain separate. */
internal class GdxVictoryLayer(context:Context,animate:Boolean,scale:Float):FrameLayout(context){
    private val particles=VictoryParticleField()
    private val state=ParticleGlState()
    private val fallback=VictoryParticles(context,animate,scale,particles)
    private val density=resources.displayMetrics.density
    private val texture=GdxTextureView(context,{GdxParticleRenderer(particles,state,density)}){
        fallback.gpuReady=it!=null
    }
    init{
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        addView(texture,LayoutParams(-1,-1))
        addView(fallback,LayoutParams(-1,-1))
        fallback.onProgress={state.progress=it;texture.requestFrame()}
    }
}

private class ParticleGlState(@Volatile var progress:Float=1f)

private class GdxParticleRenderer(private val field:VictoryParticleField,private val state:ParticleGlState,
    private val density:Float):GdxFrameRenderer{
    private var program=0;private var pos=0;private var colour=0
    private val vertices=glFloats(field.count*6*6)
    private val corners=floatArrayOf(-1f,-.6f,1f,-.6f,1f,.6f,-1f,-.6f,1f,.6f,-1f,.6f)
    override fun create(gl:GL20){
        program=glProgram(gl,
            "attribute vec2 a_pos;attribute vec4 a_colour;varying vec4 v_colour;void main(){v_colour=a_colour;gl_Position=vec4(a_pos,0.0,1.0);}",
            "precision mediump float;varying vec4 v_colour;void main(){gl_FragColor=v_colour;}")
        pos=gl.glGetAttribLocation(program,"a_pos");colour=gl.glGetAttribLocation(program,"a_colour")
    }
    override fun draw(gl:GL20,width:Int,height:Int):Long{
        val progress=state.progress
        vertices.clear()
        val size=density*3f
        for(i in 0 until field.count){
            val cx=field.x(i,progress)*width;val cy=field.y(i,progress)*height
            val angle=Math.toRadians(field.angle(i,progress).toDouble())
            val c=cos(angle).toFloat();val s=sin(angle).toFloat()
            val color=field.colour(i)
            for(k in 0 until 6){
                val x=corners[k*2]*size;val y=corners[k*2+1]*size
                vertices.put(2f*(cx+x*c-y*s)/width-1f)
                vertices.put(1f-2f*(cy+x*s+y*c)/height)
                vertices.put(Color.red(color)/255f);vertices.put(Color.green(color)/255f)
                vertices.put(Color.blue(color)/255f);vertices.put(1f)
            }
        }
        gl.glViewport(0,0,width,height);gl.glClearColor(0f,0f,0f,0f);gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        gl.glUseProgram(program)
        vertices.position(0);gl.glEnableVertexAttribArray(pos);gl.glVertexAttribPointer(pos,2,GL20.GL_FLOAT,false,24,vertices)
        vertices.position(2);gl.glEnableVertexAttribArray(colour);gl.glVertexAttribPointer(colour,4,GL20.GL_FLOAT,false,24,vertices)
        gl.glDrawArrays(GL20.GL_TRIANGLES,0,field.count*6)
        gl.glDisableVertexAttribArray(pos);gl.glDisableVertexAttribArray(colour)
        check(gl.glGetError()==GL20.GL_NO_ERROR)
        return 0L
    }
    override fun dispose(gl:GL20){if(program!=0)gl.glDeleteProgram(program);program=0}
}
