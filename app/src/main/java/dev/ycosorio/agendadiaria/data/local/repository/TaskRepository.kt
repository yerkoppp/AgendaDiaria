package dev.ycosorio.agendadiaria.data.local.repository

import dev.ycosorio.agendadiaria.data.local.dao.TaskDao
import dev.ycosorio.agendadiaria.data.local.entity.Task
import kotlinx.coroutines.flow.Flow
import kotlin.String

class TaskRepository (
    private val taskDao: TaskDao
) {

    // Definimos un ID fijo para la única fila de borrador/sesión en la BD
    private companion object {
        const val DRAFT_ID = "DRAFT_SESSION"
    }
    fun getAllTasks(): Flow<List<Task>> {
        return taskDao.getAllTasks()
    }

    suspend fun getTaskById(taskId: String): Task{
        return taskDao.getTaskById(taskId = taskId)
    }

    suspend fun addTask(task: Task){
        return taskDao.addTask(task = task)
    }

    suspend fun updateTask(task: Task){
        return taskDao.updateTask(task = task)
    }

    suspend fun deleteAllTasks(){
        return taskDao.deleteAllTasks()
    }

    suspend fun deleteTaskById(taskId: String){
        return taskDao.deleteTaskById(taskId = taskId)
    }

    suspend fun deleteDraftSession(){
        return taskDao.deleteTaskById(DRAFT_ID)
    }

    suspend fun saveSession(task: Task) {
        val session = task.copy(
            id = DRAFT_ID, // Sobrescribe el ID con el ID fijo del borrador
            isCompleted = false, // Un borrador siempre es pendiente
            timestamp = System.currentTimeMillis()
        )
        taskDao.addTask(session)
    }

    suspend fun getLastSession(): Task? {
        return try {
            // Utilizamos el método existente getTaskById, buscando el DRAFT_ID
            taskDao.getTaskById(taskId = DRAFT_ID)
        } catch (e: Exception) {
            // getTaskById lanza excepción si no lo encuentra. Si no existe, retorna null.
            null
        }
    }
}
