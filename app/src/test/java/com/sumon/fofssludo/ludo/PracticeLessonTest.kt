// SPDX-License-Identifier: GPL-3.0-only
package com.sumon.fofssludo.ludo

import org.junit.Assert.*
import org.junit.Test

class PracticeLessonTest {
    @Test fun allSevenLessonsUseRealRules(){
        val lesson=PracticeLesson()
        for((index,exercise) in PracticeLesson.exercises.withIndex()){
            assertEquals(index,lesson.index)
            assertTrue(LudoEngine.valid(lesson.state))
            assertFalse(lesson.move(0));assertFalse(lesson.pass())
            lesson.reveal()
            assertEquals(exercise.face,lesson.face)
            if(lesson.canPass)assertTrue(lesson.pass()) else assertTrue(lesson.move(lesson.legal.first()))
            assertTrue(lesson.solved)
            if(exercise.topic==PracticeLesson.Topic.CAPTURE)assertEquals(-1,lesson.state.positions[1][0])
            if(exercise.topic==PracticeLesson.Topic.SAFE)assertEquals(34,lesson.state.positions[1][0])
            if(exercise.topic==PracticeLesson.Topic.HOME)assertEquals(56,lesson.state.positions[0][0])
            assertTrue(LudoEngine.valid(lesson.state))
            if(index<PracticeLesson.exercises.lastIndex)assertTrue(lesson.next()) else assertFalse(lesson.next())
        }
    }
    @Test fun practiceRetryRestoresOnlyExerciseState(){
        val lesson=PracticeLesson()
        val live=LudoSession(LudoSession.Snapshot(LudoEngine.newGame(4,4)))
        val saved=live.snapshot
        lesson.reveal();assertTrue(lesson.move(0));lesson.reset()
        assertEquals(lesson.exercise.initial,lesson.state);assertEquals(0,lesson.face);assertFalse(lesson.solved)
        assertEquals(saved,live.snapshot)
    }
}
