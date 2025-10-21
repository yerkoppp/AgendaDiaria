package dev.ycosorio.agendadiaria.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.ycosorio.agendadiaria.data.local.entity.Task
import dev.ycosorio.agendadiaria.data.local.repository.TaskRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TaskListViewModel(
    private val taskRepository: TaskRepository? = null
) : ViewModel(){

    private val _uiStateOnlyFields = MutableStateFlow(TaskListUiState())

    // --- SECCIÓN DEL ESTADO (TaskList) ---
    private val taskListFlow: StateFlow<List<Task>> = taskRepository?.getAllTasks()
        ?.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
        ?: MutableStateFlow(emptyList())

    // --- ESTADO COMBINADO (Lo que la UI observará) ---
    // Combinamos el Flow de la BD con el Flow de los campos de texto
    val uiState: StateFlow<TaskListUiState> = combine(
        taskListFlow,
        _uiStateOnlyFields
    ) { tasks, fieldsState ->
        fieldsState.copy( // Toma el estado de los campos
            taskList = tasks, // Y le añade la lista de la BD
            isLoading = false // Asumimos que la carga terminó
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TaskListUiState(isLoading = true) // Inicia cargando
    )


    // Canal para enviar mensajes de confirmación (Snackbar) ---
    private val _snackbarMessage = MutableSharedFlow<String>()
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    // Bandera para controlar que la carga inicial se haga solo una vez ---
    private var isInitialDataLoaded = false

    fun updateNewTaskName(newName: String, ){
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskName = newName)
        }
    }

    fun updateNewTaskDescription(newDescription: String, ){
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskDescription = newDescription)
        }
    }

    fun updateNewTaskDate(newDate: String){
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskDate = newDate)
        }
    }

    fun updateNewTaskTime(newTime: String){
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskTime = newTime)
        }
    }

    fun updateNewTaskDate(taskToUpdate: Task, newDate: String){
        viewModelScope.launch {
            taskRepository?.updateTask(taskToUpdate.copy(date = newDate))
        }
    }

    fun updateNewTaskTime(taskToUpdate: Task, newTime: String){
        viewModelScope.launch {
            taskRepository?.updateTask(taskToUpdate.copy(time = newTime))
        }
    }

    fun saveTask(){
        _uiStateOnlyFields.update { currentState ->
            // Usamos la scope function 'let' para ejecutar el bloque solo si el nombre no está en blanco.
            currentState.newTaskName.trim().takeIf { it.isNotBlank() }?.let { name ->
                val newTask = Task (
                    name = name,
                    isCompleted = currentState.newTaskIsCompleted,
                    date = currentState.newTaskDate,
                    time = currentState.newTaskTime,
                    description = currentState.newTaskDescription
                )
                viewModelScope.launch {
                    taskRepository?.addTask(newTask)
                }
                return@update currentState.copy(
                    //taskList = updatedTaskList,
                    snackbarMessage = "¡Tarea '${name}' guardada!", // <-- CAMBIO: Se establece el mensaje
                    newTaskName = "",
                    newTaskDescription = "",
                    newTaskIsCompleted = false,
                    newTaskDate = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                    newTaskTime = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                )
            }
            currentState
        }


    }

    /**
     * Avisa al ViewModel que el mensaje del Snackbar ya fue mostrado.
     */
    fun snackbarMessageShown() {
        _uiStateOnlyFields.update { it.copy(snackbarMessage = null) }
    }

    fun removeTask(task: Task){
        viewModelScope.launch {
            taskRepository?.deleteTaskById(task.id)
        }

    }

    fun toggleTaskCompletion(task: Task){
       viewModelScope.launch {
           val updateTask = task.copy(isCompleted = !task.isCompleted)
           taskRepository?.updateTask(updateTask)
       }
    }

}
data class TaskListUiState(
    val taskList: List<Task> = emptyList(),
    val snackbarMessage: String? = null,
    val isLoading: Boolean = false,
    val newTaskName: String = "",
    val newTaskIsCompleted: Boolean = false,
    val newTaskDate: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
    val newTaskTime: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),
    val newTaskDescription: String = ""
)