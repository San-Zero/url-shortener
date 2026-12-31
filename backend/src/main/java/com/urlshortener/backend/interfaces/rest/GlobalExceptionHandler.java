package com.urlshortener.backend.interfaces.rest;

import com.urlshortener.backend.domain.exception.AccountSuspendedException;
import com.urlshortener.backend.domain.exception.AnonymousQuotaExhaustedException;
import com.urlshortener.backend.domain.exception.AuthenticatedUserNotFoundException;
import com.urlshortener.backend.domain.exception.AuthenticatedUserSuspendedException;
import com.urlshortener.backend.domain.exception.DailyLinkLimitReachedException;
import com.urlshortener.backend.domain.exception.DuplicateAliasException;
import com.urlshortener.backend.domain.exception.DuplicateEmailException;
import com.urlshortener.backend.domain.exception.InvalidAliasException;
import com.urlshortener.backend.domain.exception.InvalidCredentialsException;
import com.urlshortener.backend.domain.exception.InvalidRefreshTokenException;
import com.urlshortener.backend.domain.exception.LoginRequiredException;
import com.urlshortener.backend.domain.exception.RegistrationClosedException;
import com.urlshortener.backend.domain.exception.RegistrationQuotaExhaustedException;
import com.urlshortener.backend.domain.exception.UrlAccessDeniedException;
import com.urlshortener.backend.domain.exception.UrlDeactivatedException;
import com.urlshortener.backend.domain.exception.UrlExpiredException;
import com.urlshortener.backend.domain.exception.UrlNotFoundException;
import com.urlshortener.backend.infrastructure.security.ProblemDetailResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.resilience.InvocationRejectedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private record FieldViolation(String field, String detail) {}

    private final ProblemDetailResponseWriter problemWriter;

    public GlobalExceptionHandler(ProblemDetailResponseWriter problemWriter) {
        this.problemWriter = problemWriter;
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail problem && problem.getType() == null) {
            problem.setType(ProblemDetailResponseWriter.BLANK_TYPE);
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(status, "validation-error", "Validation Error", "Request validation failed");
        problem.setProperty("errors", extractFieldErrors(ex));

        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(status, "validation-error", "Validation Error", "Request validation failed");
        List<FieldViolation> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new FieldViolation(
                                result.getMethodParameter().getParameterName(), error.getDefaultMessage())))
                // 和 extractFieldErrors 一樣：先 field 再 detail，detail 可能是 null
                .sorted(Comparator.comparing(FieldViolation::field)
                        .thenComparing(FieldViolation::detail, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(status, "validation-error", "Validation Error", "Request validation failed");
        // 參數來自 controller 時才有名稱；其他來源退回 getPropertyName()（可能是 null）
        String field = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
        problem.setProperty("errors", List.of(new FieldViolation(field, "has the wrong type")));
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(
                status, "unreadable-body", "Unreadable Request Body", "Request body is missing or cannot be parsed.");

        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @ExceptionHandler(DuplicateAliasException.class)
    public ProblemDetail handleDuplicateAlias(DuplicateAliasException ex) {
        return problem(HttpStatus.CONFLICT, "duplicate-alias", "Duplicate Alias", ex.getMessage());
    }

    @ExceptionHandler(InvalidAliasException.class)
    public ProblemDetail handleInvalidAlias(InvalidAliasException ex) {
        return problem(HttpStatus.BAD_REQUEST, "invalid-alias", "Invalid Alias", ex.getMessage());
    }

    @ExceptionHandler(UrlNotFoundException.class)
    public ProblemDetail handleUrlNotFound(UrlNotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, "url-not-found", "URL Not Found", ex.getMessage());
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ProblemDetail handleDuplicateEmail(DuplicateEmailException ex) {
        return problem(HttpStatus.CONFLICT, "duplicate-email", "Duplicate Email", ex.getMessage());
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        return problem(HttpStatus.UNAUTHORIZED, "invalid-credentials", "Invalid Credentials", ex.getMessage());
    }

    @ExceptionHandler(AccountSuspendedException.class)
    public ProblemDetail handleAccountSuspended(AccountSuspendedException ex) {
        return problem(HttpStatus.FORBIDDEN, "account-suspended", "Account Suspended", ex.getMessage());
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ProblemDetail handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
        return problem(HttpStatus.UNAUTHORIZED, "invalid-refresh-token", "Invalid Refresh Token", ex.getMessage());
    }

    // 帳號不在或被停權的 token = 被撤銷的憑證：回和 token 過期一模一樣的 401（about:blank、同一句 detail、WWW-Authenticate）。
    // 格式只由 problemWriter 決定（filter 的 401 也用它），不要比照旁邊的 handler 改成回 ProblemDetail 或加 type。
    @ExceptionHandler({AuthenticatedUserNotFoundException.class, AuthenticatedUserSuspendedException.class})
    public void handleUnusableAccount(HttpServletRequest request, HttpServletResponse response) throws IOException {
        problemWriter.unauthorized(request, response);
    }

    @ExceptionHandler(UrlExpiredException.class)
    public ProblemDetail handleUrlExpired(UrlExpiredException ex) {
        return problem(HttpStatus.GONE, "url-expired", "URL Expired", ex.getMessage());
    }

    @ExceptionHandler(UrlAccessDeniedException.class)
    public ProblemDetail handleAccessDenied(UrlAccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, "access-denied", "Access Denied", ex.getMessage());
    }

    @ExceptionHandler(UrlDeactivatedException.class)
    public ProblemDetail handleUrlDeactivated(UrlDeactivatedException ex) {
        return problem(HttpStatus.GONE, "url-deactivated", "URL Deactivated", ex.getMessage());
    }

    @ExceptionHandler(RegistrationClosedException.class)
    public ProblemDetail handleRegistrationClosed(RegistrationClosedException ex) {
        return problem(HttpStatus.FORBIDDEN, "registration-closed", "Registration Closed", ex.getMessage());
    }

    // 匿名請求要用登入才有的功能（自訂 alias）：登入後重送就會成功，所以是 401 而不是 403。
    // RFC 9110 規定 401 必須帶 WWW-Authenticate，problem(...) 只產生 body，header 由 ResponseEntity 加上。
    // 不用 problemWriter.unauthorized：那是和 token 過期一樣的 about:blank，這裡要自己的 type 讓 client 分辨。
    @ExceptionHandler(LoginRequiredException.class)
    public ResponseEntity<ProblemDetail> handleLoginRequired(LoginRequiredException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problem(HttpStatus.UNAUTHORIZED, "login-required", "Login Required", ex.getMessage()));
    }

    @ExceptionHandler(AnonymousQuotaExhaustedException.class)
    public ProblemDetail handleAnonymousQuotaExhausted(AnonymousQuotaExhaustedException ex) {
        return problem(
                HttpStatus.TOO_MANY_REQUESTS,
                "anonymous-quota-exhausted",
                "Anonymous Quota Exhausted",
                ex.getMessage());
    }

    @ExceptionHandler(DailyLinkLimitReachedException.class)
    public ResponseEntity<ProblemDetail> handleDailyLinkLimitReached(DailyLinkLimitReachedException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(
                        HttpHeaders.RETRY_AFTER,
                        String.valueOf(toRetryAfterSeconds(ex.getRetryAfter().toNanos())))
                .body(problem(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "daily-link-limit-reached",
                        "Daily Link Limit Reached",
                        ex.getMessage()));
    }

    @ExceptionHandler(RegistrationQuotaExhaustedException.class)
    public ProblemDetail handleRegistrationQuotaExhausted(RegistrationQuotaExhaustedException ex) {
        return problem(
                HttpStatus.TOO_MANY_REQUESTS,
                "registration-quota-exhausted",
                "Registration Quota Exhausted",
                ex.getMessage());
    }

    // 所有 @ConcurrencyLimit 的拒絕都到這裡：第二個方法也用它時，要先分辨是哪一個，否則都會回 stats-busy
    @ExceptionHandler(InvocationRejectedException.class)
    public ProblemDetail handleStatsBusy(InvocationRejectedException ex) {
        return problem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "stats-busy",
                "Stats Busy",
                "Too many statistics requests are running. Please try again shortly.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);

        ProblemDetail problem =
                ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
        problem.setType(ProblemDetailResponseWriter.BLANK_TYPE);
        return problem;
    }

    private List<FieldViolation> extractFieldErrors(MethodArgumentNotValidException ex) {
        return ex.getBindingResult().getFieldErrors().stream()
                // 排序：Hibernate Validator 回傳的錯誤順序每次不同。nullsLast：getDefaultMessage() 是 @Nullable，
                // 這裡丟出的例外不會被任何 handler 接住，client 會收到 401 空 body（P3.6-04）
                .sorted(Comparator.comparing(FieldError::getField)
                        .thenComparing(FieldError::getDefaultMessage, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();
    }

    private static ProblemDetail problem(HttpStatusCode status, String slug, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("/problems/" + slug));
        problem.setTitle(title);
        return problem;
    }

    private static long toRetryAfterSeconds(long nanos) {
        return Math.max(1, Math.ceilDiv(nanos, 1_000_000_000));
    }
}
