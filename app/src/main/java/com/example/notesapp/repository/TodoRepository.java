package com.example.notesapp.repository;

import android.app.Application;

import androidx.lifecycle.LiveData;

import com.example.notesapp.data.NoteDatabase;
import com.example.notesapp.data.Todo;
import com.example.notesapp.data.TodoDao;

import java.util.List;

public class TodoRepository {

    private TodoDao todoDao;
    private LiveData<List<Todo>> allTodos;

    public TodoRepository(Application application) {
        NoteDatabase database = NoteDatabase.getInstance(application);
        todoDao = database.todoDao();
        allTodos = todoDao.getAllTodos();
    }

    public void insert(Todo todo) {
        NoteDatabase.databaseWriteExecutor.execute(() -> todoDao.insert(todo));
    }

    public void update(Todo todo) {
        NoteDatabase.databaseWriteExecutor.execute(() -> todoDao.update(todo));
    }

    public void delete(Todo todo) {
        NoteDatabase.databaseWriteExecutor.execute(() -> todoDao.delete(todo));
    }

    public LiveData<List<Todo>> getAllTodos() {
        return allTodos;
    }

    public void deleteAllTodos() {
        NoteDatabase.databaseWriteExecutor.execute(() -> todoDao.deleteAllTodos());
    }
}

