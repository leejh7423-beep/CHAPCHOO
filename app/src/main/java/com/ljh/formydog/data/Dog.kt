
package com.ljh.formydog.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dogs")
data class Dog(

    @PrimaryKey(autoGenerate = true)
    val dogId: Int = 0,

    val name: String,
    val age: Int,
    val size: String,
    val weight: Float

)
