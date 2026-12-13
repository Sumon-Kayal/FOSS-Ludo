// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import com.badlogic.gdx.graphics.GL20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer

internal fun glFloats(size:Int):FloatBuffer=ByteBuffer.allocateDirect(size*4).order(ByteOrder.nativeOrder()).asFloatBuffer()
private fun glInt():IntBuffer=ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asIntBuffer()

internal fun glProgram(gl:GL20,vertex:String,fragment:String):Int{
    fun shader(type:Int,source:String):Int{
        val id=gl.glCreateShader(type)
        check(id!=0)
        try{
            gl.glShaderSource(id,source);gl.glCompileShader(id)
            val status=glInt();gl.glGetShaderiv(id,GL20.GL_COMPILE_STATUS,status)
            check(status.get(0)!=0){gl.glGetShaderInfoLog(id)}
            return id
        }catch(e:RuntimeException){gl.glDeleteShader(id);throw e}
    }
    val vs=shader(GL20.GL_VERTEX_SHADER,vertex)
    try{
        val fs=shader(GL20.GL_FRAGMENT_SHADER,fragment)
        try{
            val program=gl.glCreateProgram();check(program!=0)
            try{
                gl.glAttachShader(program,vs);gl.glAttachShader(program,fs);gl.glLinkProgram(program)
                val status=glInt();gl.glGetProgramiv(program,GL20.GL_LINK_STATUS,status)
                check(status.get(0)!=0){gl.glGetProgramInfoLog(program)}
                return program
            }catch(e:RuntimeException){gl.glDeleteProgram(program);throw e}
        }finally{gl.glDeleteShader(fs)}
    }finally{gl.glDeleteShader(vs)}
}
