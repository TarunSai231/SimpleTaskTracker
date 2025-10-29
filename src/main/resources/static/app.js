// API base URL
const API_URL = 'http://localhost:8080/api/tasks';

// DOM Elements
const taskInput = document.getElementById('taskInput');
const taskList = document.getElementById('taskList');

// Event Listeners
document.addEventListener('DOMContentLoaded', fetchTasks);
taskInput.addEventListener('keypress', (e) => {
    if (e.key === 'Enter') {
        addTask();
    }
});

// Fetch all tasks
async function fetchTasks() {
    try {
        const response = await fetch(API_URL);
        const tasks = await response.json();
        renderTasks(tasks);
    } catch (error) {
        console.error('Error fetching tasks:', error);
    }
}

// Add a new task
async function addTask() {
    const title = taskInput.value.trim();
    if (!title) return;

    try {
        const response = await fetch(API_URL, {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({ title, completed: false })
        });
        
        if (response.ok) {
            taskInput.value = '';
            fetchTasks();
        }
    } catch (error) {
        console.error('Error adding task:', error);
    }
}

// Toggle task completion
async function toggleTaskCompletion(taskId, completed) {
    try {
        const task = {
            id: taskId,
            completed: !completed
        };
        
        await fetch(`${API_URL}/${taskId}`, {
            method: 'PUT',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify(task)
        });
        
        fetchTasks();
    } catch (error) {
        console.error('Error updating task:', error);
    }
}

// Delete a task
async function deleteTask(taskId) {
    try {
        await fetch(`${API_URL}/${taskId}`, {
            method: 'DELETE'
        });
        
        fetchTasks();
    } catch (error) {
        console.error('Error deleting task:', error);
    }
}

// Render tasks to the DOM
function renderTasks(tasks) {
    taskList.innerHTML = '';
    
    tasks.forEach(task => {
        const li = document.createElement('li');
        li.className = 'task-item';
        
        const checkbox = document.createElement('input');
        checkbox.type = 'checkbox';
        checkbox.className = 'task-checkbox';
        checkbox.checked = task.completed;
        checkbox.onchange = () => toggleTaskCompletion(task.id, task.completed);
        
        const title = document.createElement('span');
        title.className = `task-title ${task.completed ? 'completed' : ''}`;
        title.textContent = task.title;
        
        const deleteBtn = document.createElement('button');
        deleteBtn.className = 'delete-btn';
        deleteBtn.textContent = 'Delete';
        deleteBtn.onclick = () => deleteTask(task.id);
        
        li.appendChild(checkbox);
        li.appendChild(title);
        li.appendChild(deleteBtn);
        
        taskList.appendChild(li);
    });
}
