package dev.ycosorio.agendadiaria.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.ycosorio.agendadiaria.data.local.TaskDatabase
import dev.ycosorio.agendadiaria.data.local.repository.TaskRepository
import dev.ycosorio.agendadiaria.view.screens.AddTaskScreen
import dev.ycosorio.agendadiaria.view.screens.DetailsScreen
import dev.ycosorio.agendadiaria.view.screens.HomeScreen
import dev.ycosorio.agendadiaria.view.screens.TaskListScreen
import dev.ycosorio.agendadiaria.viewmodel.TaskListViewModel
import dev.ycosorio.agendadiaria.data.toDetails

@Composable
fun AppNavigation(){
    val navController = rememberNavController()
    // 3. Obtenemos el contexto
    val context = LocalContext.current.applicationContext

    // 4. Creamos las instancias reales
    // Usamos 'remember' para que no se re-creen en cada recomposición
    val database = remember { TaskDatabase.getDatabase(context) }
    val repository = remember { TaskRepository(database.taskDao()) }

    val taskListViewModel: TaskListViewModel = viewModel {
        TaskListViewModel(taskRepository = repository) // <-- el repo real
    }

    NavHost(navController = navController, startDestination = Home){
        composable<Home>{
            HomeScreen(
                taskListViewModel = taskListViewModel, // 💡 MODIFICADO: Pasar el ViewModel
                navigateToTaskList = { navController.navigate(TaskList) }, // El botón seguirá yendo a la lista
                navigateToAddTask = { navController.navigate(AddTask) }
            )
        }
        composable<AddTask>{

            val uiState by taskListViewModel.uiState.collectAsStateWithLifecycle()

            AddTaskScreen(
                navigateToTaskList = { navController.navigateUp() },
                taskListViewModel = taskListViewModel,
                onNavigateBack = { navController.navigateUp() }

            )
        }
        composable<TaskList>{
            TaskListScreen(
                taskListViewModel = taskListViewModel,
                onNavigateBack = { navController.navigateUp() },
                navigateToAddTask = { navController.navigate(AddTask) },
                navigateToDetails = { task ->
                    navController.navigate(task.toDetails())
                }
            )
        }
        composable<Details>{ backStackEntry->
            var details = backStackEntry.toRoute<Details>()

            DetailsScreen(
                name = details.name,
                isCompleted = details.isCompleted,
                date = details.date,
                time = details.time,
                description = details.description,
                onNavigateBack = { navController.navigateUp() }
            )
        }
    }
}
