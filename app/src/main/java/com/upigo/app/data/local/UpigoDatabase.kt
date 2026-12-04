package com.upigo.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.upigo.app.data.local.converter.RoomConverters
import com.upigo.app.data.local.dao.AcademicRecordDao
import com.upigo.app.data.local.dao.ClassScheduleDao
import com.upigo.app.data.local.dao.ExamDao
import com.upigo.app.data.local.dao.StudentProfileDao
import com.upigo.app.data.local.dao.TaskDao
import com.upigo.app.data.local.entity.AcademicRecordEntity
import com.upigo.app.data.local.entity.ClassScheduleEntity
import com.upigo.app.data.local.entity.ExamEntity
import com.upigo.app.data.local.entity.StudentProfileEntity
import com.upigo.app.data.local.entity.TaskEntity

@Database(
    entities = [
        StudentProfileEntity::class,
        ClassScheduleEntity::class,
        ExamEntity::class,
        TaskEntity::class,
        AcademicRecordEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class UpigoDatabase : RoomDatabase() {
    abstract fun studentProfileDao(): StudentProfileDao
    abstract fun classScheduleDao(): ClassScheduleDao
    abstract fun examDao(): ExamDao
    abstract fun taskDao(): TaskDao
    abstract fun academicRecordDao(): AcademicRecordDao

    companion object {
        const val DATABASE_NAME = "upigo_database"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE student_profiles ADD COLUMN curp TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE student_profiles ADD COLUMN modality TEXT NOT NULL DEFAULT 'MODALIDAD ESCOLARIZADA'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE class_schedules ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE exams ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE academic_records ADD COLUMN ownerUserId TEXT NOT NULL DEFAULT ''"
                )
            }
        }
    }
}
