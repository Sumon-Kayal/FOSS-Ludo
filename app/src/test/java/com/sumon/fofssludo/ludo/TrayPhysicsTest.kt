package com.sumon.fofssludo.ludo
import com.sumon.fofssludo.ui.TrayPhysics
import org.junit.Assert.*
import org.junit.Test
class TrayPhysicsTest {
    @Test fun boundedAndSettled(){
        for(force in listOf(.6f,1f,1.5f))for(dx in listOf(-1f,1f))for(dy in listOf(-1f,1f)){
            val path=TrayPhysics.trajectory(TrayPhysics.Throw(force,dx,dy),dx,dy)
            assertTrue(path.all{it.x in -.28f.. .28f&&it.y in -.12f.. .12f&&it.z in 0f.. .25f})
            val last=TrayPhysics.sample(path,1f)
            assertEquals(0f,last.x,.0001f);assertEquals(0f,last.y,.0001f)
            assertEquals(0f,last.z,.0001f);assertEquals(0f,last.spin,.0001f)
        }
    }
    @Test fun swipesReverseDirection(){
        val a=TrayPhysics.trajectory(TrayPhysics.Throw(1f,1f,0f))
        val b=TrayPhysics.trajectory(TrayPhysics.Throw(1f,-1f,0f))
        assertTrue(a[10].x>0f);assertTrue(b[10].x<0f)
    }
}
