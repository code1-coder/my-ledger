package com.example.homework.ui.entry;

import android.app.Application;
import android.database.SQLException;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.homework.data.local.SqliteLedgerRepository;
import com.example.homework.domain.ledger.LedgerRepository;
import com.example.homework.model.LedgerEntry;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 在页面重建期间保留任务和结果，避免重复提交或遗漏已完成的操作。 */
public final class EntryFormViewModel extends AndroidViewModel {

    enum Status { IDLE, LOADING, READY, SAVING, DELETING, FINISHED, LOAD_FAILED, WRITE_FAILED }

    static final class State {
        final Status status;
        final LedgerEntry entry;
        final String operation;
        final long entryId;

        State(Status status, LedgerEntry entry, String operation, long entryId) {
            this.status = status;
            this.entry = entry;
            this.operation = operation;
            this.entryId = entryId;
        }
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final SqliteLedgerRepository sqlite;
    private final LedgerRepository repository;
    private final MutableLiveData<State> state = new MutableLiveData<>(
            new State(Status.IDLE, null, null, 0));

    public EntryFormViewModel(@NonNull Application application) {
        super(application);
        sqlite = new SqliteLedgerRepository(application);
        repository = sqlite;
    }

    LiveData<State> state() {
        return state;
    }

    void load(long entryId) {
        Status status = state.getValue().status;
        if (status != Status.IDLE && status != Status.LOAD_FAILED) {
            return;
        }
        state.setValue(new State(Status.LOADING, null, null, entryId));
        executor.execute(() -> {
            try {
                LedgerEntry entry = repository.getEntry(entryId);
                state.postValue(entry == null
                        ? new State(Status.FINISHED, null, EntryFormActivity.OPERATION_MISSING, entryId)
                        : new State(Status.READY, entry, null, entryId));
            } catch (SQLException exception) {
                state.postValue(new State(Status.LOAD_FAILED, null, null, entryId));
            }
        });
    }

    void save(LedgerEntry entry) {
        boolean editing = entry.getId() > 0;
        if (!canWrite(editing)) {
            return;
        }
        String operation = editing ? EntryFormActivity.OPERATION_UPDATED : EntryFormActivity.OPERATION_CREATED;
        state.setValue(new State(Status.SAVING, null, operation, entry.getId()));
        executor.execute(() -> {
            try {
                long id = editing ? entry.getId() : repository.insertEntry(entry);
                if (editing && !repository.updateEntry(entry)) {
                    state.postValue(new State(Status.FINISHED, null, EntryFormActivity.OPERATION_MISSING, id));
                } else {
                    state.postValue(new State(Status.FINISHED, null, operation, id));
                }
            } catch (SQLException | IllegalArgumentException | IllegalStateException exception) {
                state.postValue(new State(Status.WRITE_FAILED, null, operation, entry.getId()));
            }
        });
    }

    void delete(long entryId) {
        if (!canWrite(true)) {
            return;
        }
        String operation = EntryFormActivity.OPERATION_DELETED;
        state.setValue(new State(Status.DELETING, null, operation, entryId));
        executor.execute(() -> {
            try {
                boolean deleted = repository.deleteEntry(entryId);
                state.postValue(new State(Status.FINISHED, null,
                        deleted ? operation : EntryFormActivity.OPERATION_MISSING, entryId));
            } catch (SQLException exception) {
                state.postValue(new State(Status.WRITE_FAILED, null, operation, entryId));
            }
        });
    }

    private boolean canWrite(boolean editing) {
        Status status = state.getValue().status;
        return status == Status.WRITE_FAILED || (editing ? status == Status.READY : status == Status.IDLE);
    }

    @Override
    protected void onCleared() {
        // 与查询和写入使用同一队列，等正在执行的操作结束再关闭连接。
        executor.execute(sqlite::close);
        executor.shutdown();
    }
}
