package com.moodland.ui.support;

import com.moodland.domain.auth.AuthException;
import com.moodland.infrastructure.http.ApiException;
import com.moodland.infrastructure.launcher.InstallException;
import javafx.application.Platform;

import java.io.UncheckedIOException;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Runs slow work on virtual threads and hands results back to the JavaFX thread. */
public final class Async {

    private static final ExecutorService EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    private Async() {
    }

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<String> onError) {
        CompletableFuture.supplyAsync(() -> {
            try {
                return work.call();
            } catch (Exception e) {
                throw new CompletionException(e);
            }
        }, EXECUTOR).whenComplete((result, error) -> Platform.runLater(() -> {
            if (error == null) {
                onSuccess.accept(result);
            } else {
                onError.accept(message(error));
            }
        }));
    }

    /** A message that makes sense to the user, whatever went wrong. */
    public static String message(Throwable error) {
        var cause = error;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return switch (cause) {
            case AuthException auth -> auth.getMessage();
            case InstallException install -> install.getMessage();
            case ApiException api -> api.getMessage() + ". Revisa tu conexión a internet.";
            case UncheckedIOException io -> "Error de archivos: " + io.getMessage();
            case IllegalArgumentException invalid -> invalid.getMessage();
            case IllegalStateException invalid -> invalid.getMessage();
            default -> "Algo salió mal: " + (cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
        };
    }
}
