// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fossludo.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.opengl.GLUtils
import android.widget.FrameLayout
import com.badlogic.gdx.graphics.GL20
import com.caverock.androidsvg.SVG
import com.sumon.fossludo.ludo.LudoBoardView

/** GPU static table/board layer. Native overlay retains exact hit geometry and all dynamic markers. */
internal class GdxBoardLayer(context:Context,private val board:LudoBoardView,
    theme:GameTheme,background:TableBackground):FrameLayout(context){
    private val state=BoardGlState(board.quarterTurns)
    private val texture=GdxTextureView(context,{
        GdxBoardRenderer(context.applicationContext,theme,background,state)
    }){rotation->board.gpuStaticReady=rotation!=null&&rotation==board.quarterTurns}
    init{
        addView(texture,LayoutParams(-1,-1))
        addView(board,LayoutParams(-1,-1))
        board.onBoardRotation={state.rotation=it;texture.requestFrame()}
    }
    override fun onDetachedFromWindow(){board.gpuStaticReady=false;super.onDetachedFromWindow()}
}

private class BoardGlState(@Volatile var rotation:Int)

private class GdxBoardRenderer(private val context:Context,private val theme:GameTheme,
    private val background:TableBackground,private val state:BoardGlState):GdxFrameRenderer{
    private var program=0
    private var tableTexture=0
    private var boardTexture=0
    private var pos=0;private var uv=0;private var sampler=0
    private val vertices=glFloats(16)
    override fun create(gl:GL20){
        program=glProgram(gl,
            "attribute vec2 a_pos; attribute vec2 a_uv; varying vec2 v_uv; void main(){v_uv=a_uv;gl_Position=vec4(a_pos,0.0,1.0);}",
            "precision mediump float; varying vec2 v_uv; uniform sampler2D u_tex; void main(){gl_FragColor=texture2D(u_tex,v_uv);}")
        pos=gl.glGetAttribLocation(program,"a_pos");uv=gl.glGetAttribLocation(program,"a_uv")
        sampler=gl.glGetUniformLocation(program,"u_tex")
        tableTexture=upload(gl,background.path(theme),512)
        boardTexture=upload(gl,theme.boardAsset(),1024)
    }
    private fun upload(gl:GL20,path:String,size:Int):Int{
        val bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        var id=0
        try{
            val picture=SVG.getFromAsset(context.assets,"svg/"+path).renderToPicture()
            Canvas(bitmap).drawPicture(picture,RectF(0f,0f,size.toFloat(),size.toFloat()))
            id=gl.glGenTexture();check(id!=0)
            gl.glBindTexture(GL20.GL_TEXTURE_2D,id)
            gl.glTexParameteri(GL20.GL_TEXTURE_2D,GL20.GL_TEXTURE_MIN_FILTER,GL20.GL_LINEAR)
            gl.glTexParameteri(GL20.GL_TEXTURE_2D,GL20.GL_TEXTURE_MAG_FILTER,GL20.GL_LINEAR)
            gl.glTexParameteri(GL20.GL_TEXTURE_2D,GL20.GL_TEXTURE_WRAP_S,GL20.GL_CLAMP_TO_EDGE)
            gl.glTexParameteri(GL20.GL_TEXTURE_2D,GL20.GL_TEXTURE_WRAP_T,GL20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GL20.GL_TEXTURE_2D,0,bitmap,0)
            check(gl.glGetError()==GL20.GL_NO_ERROR)
            return id
        }catch(e:Exception){if(id!=0)gl.glDeleteTexture(id);throw IllegalStateException("Board texture upload failed",e)}
        finally{bitmap.recycle()}
    }
    override fun draw(gl:GL20,width:Int,height:Int):Int{
        val rotation=state.rotation
        gl.glViewport(0,0,width,height)
        val c=theme.background
        gl.glClearColor(Color.red(c)/255f,Color.green(c)/255f,Color.blue(c)/255f,1f)
        gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_ONE,GL20.GL_ONE_MINUS_SRC_ALPHA)
        gl.glUseProgram(program);gl.glActiveTexture(GL20.GL_TEXTURE0);gl.glUniform1i(sampler,0)
        quad(gl,tableTexture,1f,1f,0)
        val size=minOf(width,height).toFloat()
        quad(gl,boardTexture,size/width,size/height,rotation)
        gl.glDisable(GL20.GL_BLEND)
        check(gl.glGetError()==GL20.GL_NO_ERROR)
        return rotation
    }
    private fun quad(gl:GL20,id:Int,halfX:Float,halfY:Float,rotation:Int){
        vertices.clear()
        // Four screen corners in clockwise order. Texture coordinates are rotated
        // inversely so the artwork follows Canvas.rotate(quarterTurns*90).
        for(i in 0..3){
            val source=GdxBoardQuad.sourceCorner(i,rotation)
            vertices.put(if(i==0||i==3)-halfX else halfX)
            vertices.put(if(i<2)halfY else -halfY)
            vertices.put(if(source==0||source==3)0f else 1f)
            vertices.put(if(source<2)0f else 1f)
        }
        gl.glBindTexture(GL20.GL_TEXTURE_2D,id)
        vertices.position(0);gl.glEnableVertexAttribArray(pos);gl.glVertexAttribPointer(pos,2,GL20.GL_FLOAT,false,16,vertices)
        vertices.position(2);gl.glEnableVertexAttribArray(uv);gl.glVertexAttribPointer(uv,2,GL20.GL_FLOAT,false,16,vertices)
        gl.glDrawArrays(GL20.GL_TRIANGLE_FAN,0,4)
        gl.glDisableVertexAttribArray(pos);gl.glDisableVertexAttribArray(uv)
    }
    override fun dispose(gl:GL20){
        if(boardTexture!=0)gl.glDeleteTexture(boardTexture)
        if(tableTexture!=0)gl.glDeleteTexture(tableTexture)
        if(program!=0)gl.glDeleteProgram(program)
        boardTexture=0;tableTexture=0;program=0
    }
}
