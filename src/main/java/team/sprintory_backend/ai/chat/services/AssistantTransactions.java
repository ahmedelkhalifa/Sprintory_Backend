package team.sprintory_backend.ai.chat.services;

import jakarta.annotation.PreDestroy;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.*;
import java.util.function.Supplier;

/** Short DB work on a separate bounded pool: no HTTP open-in-view session or pinned connection
 * across an LLM wait; never nest the agent's own executor. */
@Component
public class AssistantTransactions {
    private final ExecutorService pool = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(128), new ThreadPoolExecutor.AbortPolicy());
    private final TransactionTemplate writes;
    private final TransactionTemplate snapshot;

    public AssistantTransactions(PlatformTransactionManager manager) {
        writes = new TransactionTemplate(manager);
        snapshot = new TransactionTemplate(manager);
        snapshot.setReadOnly(true);
        snapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    public <T> T write(Supplier<T> operation) { return run(writes,operation); }
    public <T> T read(Supplier<T> operation) { return run(snapshot,operation); }
    public void write(Runnable operation) { write(() -> { operation.run(); return null; }); }

    private <T> T run(TransactionTemplate tx,Supplier<T> operation) {
        var executor = new DelegatingSecurityContextExecutor(pool,SecurityContextHolder.getContext());
        try {
            return CompletableFuture.supplyAsync(() -> tx.execute(status -> operation.get()),executor).get();
        } catch (RejectedExecutionException e) {
            throw team.sprintory_backend.ai.agent.exceptions.AiException.unavailable();
        } catch (ExecutionException e) {
            if(e.getCause() instanceof RuntimeException failure) throw failure;
            throw new IllegalStateException("Assistant storage failed.",e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Assistant storage interrupted.");
        }
    }

    @PreDestroy
    void close() { pool.shutdown(); }
}
