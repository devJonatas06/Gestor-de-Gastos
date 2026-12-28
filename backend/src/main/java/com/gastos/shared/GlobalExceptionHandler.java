package com.gastos.shared;

import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/** Converte erros em ProblemDetail com {@code code} e texto em pt-BR (contracts/openapi.yaml Problem). */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    private static final String INVALID_DATA = "Dados inválidos.";
    private static final Set<Integer> STORAGE_ERRORS = Set.of(SQLiteErrorCode.SQLITE_FULL.code,
            SQLiteErrorCode.SQLITE_IOERR.code, SQLiteErrorCode.SQLITE_READONLY.code,
            SQLiteErrorCode.SQLITE_CANTOPEN.code);

    /** Campo inválido, como em {@code errors[]} do contrato. */
    public record FieldProblem(String field, String message) {
    }

    @ExceptionHandler(BusinessException.class)
    ProblemDetail handleBusiness(BusinessException e) {
        return problem(e.status(), e.code(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return validationProblem(INVALID_DATA, List.of(new FieldProblem(e.getName(), "Valor inválido.")));
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail handleUnexpected(Exception e) {
        if (isStorageFailure(e)) {
            LOG.error("Falha de gravação: {}", e.getClass().getName());
            return problem(HttpStatus.INSUFFICIENT_STORAGE, "STORAGE_FAILURE",
                    "Não foi possível gravar. Verifique o espaço em disco.");
        }
        logWithoutMessage(e);
        if (e instanceof DataIntegrityViolationException) {
            return problem(HttpStatus.CONFLICT, "CONFLICT", "A operação conflita com os dados existentes.");
        }
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "UNEXPECTED_ERROR", "Erro inesperado.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldProblem> errors = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldProblem(error.getField(), error.getDefaultMessage())).toList();
        String detail = errors.isEmpty() ? INVALID_DATA : errors.getFirst().message();
        return ResponseEntity.unprocessableContent().body(validationProblem(detail, errors));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return ResponseEntity.unprocessableContent().body(validationProblem(INVALID_DATA, List.of()));
    }

    /** Demais erros do Spring MVC (404, 405, 413...): troca o texto em inglês e acrescenta o código. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        HttpStatus resolved = HttpStatus.valueOf(status.value());
        String detail = switch (resolved) {
            case NOT_FOUND -> "Não encontrado.";
            case CONTENT_TOO_LARGE -> "O arquivo passa de 10 MB.";
            default -> resolved.is5xxServerError() ? "Erro inesperado." : INVALID_DATA;
        };
        return new ResponseEntity<>(problem(resolved, resolved.name(), detail), headers, status);
    }

    private static ProblemDetail validationProblem(String detail, List<FieldProblem> errors) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_CONTENT, VALIDATION_ERROR, detail);
        problem.setProperty("errors", errors);
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setProperty("code", code);
        return problem;
    }

    private static boolean isStorageFailure(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof SQLiteException sqlite) {
                return STORAGE_ERRORS.contains(sqlite.getResultCode().code & 0xFF);
            }
        }
        return false;
    }

    /** A mensagem da exceção pode trazer dados do usuário; o log leva só os tipos e o local (FR-041). */
    private static void logWithoutMessage(Exception e) {
        StackTraceElement[] stack = e.getStackTrace();
        Throwable cause = e.getCause();
        LOG.error("Erro inesperado: {} (causa: {}) em {}", e.getClass().getName(),
                cause == null ? "-" : cause.getClass().getName(), stack.length == 0 ? "-" : stack[0]);
    }
}
