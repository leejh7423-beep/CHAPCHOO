
package com.ljh.formydog.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Dog::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    // DAO 연결
    abstract fun dogDao(): DogDao

    companion object {

        private var INSTANCE: AppDatabase? = null

        // 버전 1에서 버전 3으로 변경
        // 기존 품종 열을 제거하고 크기 열 추가
        private val MIGRATION_1_3 = object : Migration(1, 3) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    CREATE TABLE dogs_new (
                        dogId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        age INTEGER NOT NULL,
                        size TEXT NOT NULL DEFAULT '중형견',
                        weight REAL NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    INSERT INTO dogs_new (dogId, name, age, size, weight)
                    SELECT dogId, name, age, '중형견', weight
                    FROM dogs
                    """.trimIndent()
                )

                db.execSQL("DROP TABLE dogs")

                db.execSQL(
                    "ALTER TABLE dogs_new RENAME TO dogs"
                )
            }
        }

        // 버전 2에서 버전 3으로 변경
        // 기존 품종 없는 테이블에 크기 열 추가
        private val MIGRATION_2_3 = object : Migration(2, 3) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    ALTER TABLE dogs
                    ADD COLUMN size TEXT NOT NULL DEFAULT '중형견'
                    """.trimIndent()
                )
            }
        }

        // 데이터베이스 생성 또는 기존 객체 반환
        fun getDatabase(context: Context): AppDatabase {

            if (INSTANCE == null) {

                INSTANCE = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "formydog_database"
                )
                    .addMigrations(
                        MIGRATION_1_3,
                        MIGRATION_2_3
                    )
                    .build()
            }

            return INSTANCE!!
        }
    }
}
