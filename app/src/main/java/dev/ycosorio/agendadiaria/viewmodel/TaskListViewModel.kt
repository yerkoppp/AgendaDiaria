package dev.ycosorio.agendadiaria.viewmodel

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.ycosorio.agendadiaria.data.local.entity.Task
import dev.ycosorio.agendadiaria.data.local.repository.TaskRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TaskListViewModel(
    private val taskRepository: TaskRepository? = null
) : ViewModel(), LifecycleEventObserver{

    companion object{
        private const val DRAFT_ID = "DRAFT_SESSION"
    }

    private val _hasDraft = MutableStateFlow(false)
    val hasDraft: StateFlow<Boolean> = _hasDraft.asStateFlow()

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

    //Estado de la app
    private val _uiStateIsRunning = MutableStateFlow(false)
    val uiStateIsRunning: StateFlow<Boolean> = _uiStateIsRunning.asStateFlow()

    var appJob: Job? = null
    // Canal para enviar mensajes de confirmación (Snackbar) ---
    private val _snackbarMessage = MutableSharedFlow<String>()
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    init {
        // Observa el ciclo de vida de toda la app
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)

        // Carga el último estado
        appJob = viewModelScope.launch {
            val lastSession = taskRepository?.getLastSession()
            if (lastSession != null &&
                lastSession.id == DRAFT_ID &&
                lastSession.name.isNotBlank()) {
                _hasDraft.value = true
                _uiStateOnlyFields.update {
                    it.copy(
                        newTaskName = lastSession.name,
                        newTaskDescription = lastSession.description,

                    )
                }
               // _uiStateIsRunning.value = true
            } else {
                // Si no hay borrador válido, asegurarse de eliminarlo
                taskRepository?.deleteDraftSession()
            }
        }
    }


    fun updateNewTaskName(newName: String, ) {
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskName = newName)
        }
        saveDraftIfRunning()
    }

    fun updateNewTaskDescription(newDescription: String, ) {
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskDescription = newDescription)
        }
        saveDraftIfRunning()
    }

    fun updateNewTaskDate(newDate: String) {
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskDate = newDate)
        }
        saveDraftIfRunning()
    }

    fun updateNewTaskTime(newTime: String) {
        _uiStateOnlyFields.update { currentState ->
            currentState.copy(newTaskTime = newTime)
        }
        saveDraftIfRunning()
    }

    fun updateNewTaskDate(taskToUpdate: Task, newDate: String) {
        viewModelScope.launch {
            taskRepository?.updateTask(taskToUpdate.copy(date = newDate))
        }
        saveDraftIfRunning()
    }

    fun updateNewTaskTime(taskToUpdate: Task, newTime: String) {
        viewModelScope.launch {
            taskRepository?.updateTask(taskToUpdate.copy(time = newTime))
        }
        saveDraftIfRunning()
    }

    fun saveTask() {
        _uiStateOnlyFields.update { currentState ->
            // Usamos la scope function 'let' para ejecutar el bloque solo si el nombre no está en blanco.
            currentState.newTaskName.trim().takeIf { it.isNotBlank() }?.let { name ->
                val newTask = Task(
                    name = name,
                    isCompleted = currentState.newTaskIsCompleted,
                    date = currentState.newTaskDate,
                    time = currentState.newTaskTime,
                    description = currentState.newTaskDescription,
                    timestamp = System.currentTimeMillis()
                )

                viewModelScope.launch {
                    taskRepository?.deleteDraftSession()
                    taskRepository?.addTask(newTask)
                    _hasDraft.value = false
                    _uiStateIsRunning.value = false
                }
                return@update currentState.copy(
                    //taskList = updatedTaskList,
                    snackbarMessage = "¡Tarea '${name}' guardada!", // <-- CAMBIO: Se establece el mensaje
                    newTaskName = "",
                    newTaskDescription = "",
                    newTaskIsCompleted = false,
                    newTaskDate = LocalDateTime.now()
                        .format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                    newTaskTime = LocalDateTime.now()
                        .format(DateTimeFormatter.ofPattern("HH:mm"))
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

    fun removeTask(task: Task) {
        viewModelScope.launch {
            taskRepository?.deleteTaskById(task.id)
        }

    }

    fun toggleTaskCompletion(task: Task) {
        viewModelScope.launch {
            val updateTask = task.copy(isCompleted = !task.isCompleted)
            taskRepository?.updateTask(updateTask)
        }
    }

    private fun saveSession(task: Task) {
        viewModelScope.launch {
            taskRepository?.saveSession(task.copy(id = DRAFT_ID))
        }
    }

    fun saveDraftNow() {
        saveSession(createDraftFromCurrentState())
    }
    fun activateRunning() {
        _uiStateIsRunning.value = true
    }
    private fun pauseForBackground() {
        _uiStateIsRunning.value = false
        appJob?.cancel()
        saveSession(createDraftFromCurrentState())

    }

    override fun onCleared() {
        super.onCleared()
        appJob?.cancel()
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)

    }

    override fun onStateChanged(
        source: LifecycleOwner,
        event: Lifecycle.Event
    ) {
        when (event) {
            Lifecycle.Event.ON_STOP -> {
                // La app va a segundo plano
                if (_uiStateIsRunning.value) {
                    // Pausamos la escritura
                    pauseForBackground()
                }
            }

            Lifecycle.Event.ON_RESUME -> {

            }

            else -> {} // Ignorar otros eventos (ON_CREATE, ON_START, etc.)
        }
    }

    private fun createDraftFromCurrentState(): Task {
        val currentState = _uiStateOnlyFields.value
        return Task(
            id = DRAFT_ID,
            name = currentState.newTaskName,
            isCompleted = currentState.newTaskIsCompleted,
            date = currentState.newTaskDate,
            time = currentState.newTaskTime,
            description = currentState.newTaskDescription,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun saveDraftIfRunning() {
        if (_uiStateIsRunning.value) {
            saveSession(createDraftFromCurrentState())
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