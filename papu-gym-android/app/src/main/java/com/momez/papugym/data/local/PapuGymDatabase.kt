package com.momez.papugym.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RoutinePlanEntity::class,
        RoutineDayEntity::class,
        RoutineDayExerciseEntity::class,
        SessionEntity::class,
        WorkoutSetEntity::class,
        ExerciseHistoryCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PapuGymDatabase : RoomDatabase() {

    abstract fun gymDao(): GymDao

    companion object {
        fun create(context: Context): PapuGymDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                PapuGymDatabase::class.java,
                "papu_gym.db"
            ).fallbackToDestructiveMigration(dropAllTables = true).build()
    }
}
