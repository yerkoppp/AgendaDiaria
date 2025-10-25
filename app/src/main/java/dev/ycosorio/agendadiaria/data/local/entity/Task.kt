package dev.ycosorio.agendadiaria.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "tasks")
data class Task (
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isCompleted: Boolean = false,
    val date: String,
    val time: String,
    val description: String,
    val timestamp: Long

)

