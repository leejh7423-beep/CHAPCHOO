
package com.ljh.formydog.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete

@Dao
interface DogDao {

    // 강아지 정보 저장
    @Insert
    fun insertDog(dog: Dog)

    // 강아지 정보 조회
    @Query("SELECT * FROM dogs")
    fun getAllDogs(): List<Dog>

    // 강아지 정보 수정
    @Update
    fun updateDog(dog: Dog)

    // 강아지 정보 삭제
    @Delete
    fun deleteDog(dog: Dog)
}
