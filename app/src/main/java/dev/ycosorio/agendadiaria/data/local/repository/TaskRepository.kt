package dev.ycosorio.agendadiaria.data.local.repository

import dev.ycosorio.agendadiaria.data.local.dao.TaskDao
import dev.ycosorio.agendadiaria.data.local.entity.Task
import kotlinx.coroutines.flow.Flow

class TaskRepository (
    private val taskDao: TaskDao
) {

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
}
