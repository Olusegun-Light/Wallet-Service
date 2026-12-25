package com.olusegunlight.wallet.common.exception;

import com.olusegunlight.wallet.auth.service.InvalidLoginCodeException;
import com.olusegunlight.wallet.auth.service.InvalidRefreshTokenException;
import com.olusegunlight.wallet.auth.service.TooManyLoginAttemptsException;
import com.olusegunlight.wallet.balance.service.WalletNotFoundException;
import com.olusegunlight.wallet.kyc.entity.CannotApproveOwnRequestException;
import com.olusegunlight.wallet.kyc.entity.RequestAlreadyDecidedException;
import com.olusegunlight.wallet.kyc.service.RequestAlreadyPendingException;
import com.olusegunlight.wallet.kyc.service.TierRequestNotFoundException;
import com.olusegunlight.wallet.ledger.client.LedgerRejectedException;
import com.olusegunlight.wallet.ledger.client.LedgerUnavailableException;
import com.olusegunlight.wallet.limit.rule.TransferLimitExceededException;
import com.olusegunlight.wallet.payment.entity.IllegalPaymentTransitionException;
import com.olusegunlight.wallet.payment.provider.PaymentProviderUnavailableException;
import com.olusegunlight.wallet.payment.service.PaymentNotFoundException;
import com.olusegunlight.wallet.transfer.service.CannotSendToSelfException;
import com.olusegunlight.wallet.transfer.service.IdempotencyKeyReusedException;
import com.olusegunlight.wallet.transfer.service.InvalidIdempotencyKeyException;
import com.olusegunlight.wallet.transfer.service.RecipientNotFoundException;
import com.olusegunlight.wallet.transfer.service.TooManyTransfersException;
import com.olusegunlight.wallet.user.service.CannotChangeOwnRoleException;
import com.olusegunlight.wallet.user.service.EmailAlreadyRegisteredException;
import com.olusegunlight.wallet.user.service.UserNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    ProblemDetail handleEmailAlreadyRegistered(EmailAlreadyRegisteredException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Email already registered");
        problem.setProperty("code", "EMAIL_ALREADY_REGISTERED");
        return problem;
    }

    @ExceptionHandler(UserNotFoundException.class)
    ProblemDetail handleUserNotFound(UserNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("User not found");
        problem.setProperty("code", "USER_NOT_FOUND");
        return problem;
    }

    @ExceptionHandler(CannotChangeOwnRoleException.class)
    ProblemDetail handleCannotChangeOwnRole(CannotChangeOwnRoleException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Cannot change own role");
        problem.setProperty("code", "CANNOT_CHANGE_OWN_ROLE");
        return problem;
    }

    @ExceptionHandler(WalletNotFoundException.class)
    ProblemDetail handleWalletNotFound(WalletNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Wallet not found");
        problem.setProperty("code", "WALLET_NOT_FOUND");
        return problem;
    }

    @ExceptionHandler(LedgerUnavailableException.class)
    ResponseEntity<ProblemDetail> handleLedgerUnavailable(LedgerUnavailableException ex) {
        log.warn("Ledger unavailable: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Balances are temporarily unavailable. Please try again shortly.");
        problem.setTitle("Ledger unavailable");
        problem.setProperty("code", "LEDGER_UNAVAILABLE");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "30")
                .body(problem);
    }

    @ExceptionHandler(TooManyLoginAttemptsException.class)
    ResponseEntity<ProblemDetail> handleTooManyLoginAttempts(TooManyLoginAttemptsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problem.setTitle("Too many login attempts");
        problem.setProperty("code", "TOO_MANY_LOGIN_ATTEMPTS");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(InvalidLoginCodeException.class)
    ProblemDetail handleInvalidLoginCode(InvalidLoginCodeException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Invalid sign-in code");
        problem.setProperty("code", "INVALID_LOGIN_CODE");
        return problem;
    }

    @ExceptionHandler(TooManyTransfersException.class)
    ResponseEntity<ProblemDetail> handleTooManyTransfers(TooManyTransfersException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        problem.setTitle("Too many transfers");
        problem.setProperty("code", "TOO_MANY_TRANSFERS");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(RecipientNotFoundException.class)
    ProblemDetail handleRecipientNotFound(RecipientNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Recipient not found");
        problem.setProperty("code", "RECIPIENT_NOT_FOUND");
        return problem;
    }

    @ExceptionHandler(CannotSendToSelfException.class)
    ProblemDetail handleCannotSendToSelf(CannotSendToSelfException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        problem.setTitle("Cannot send to yourself");
        problem.setProperty("code", "CANNOT_SEND_TO_SELF");
        return problem;
    }

    @ExceptionHandler(IdempotencyKeyReusedException.class)
    ProblemDetail handleIdempotencyKey(IdempotencyKeyReusedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        problem.setTitle("Idempotency key reused");
        problem.setProperty("code", "IDEMPOTENCY_KEY_REUSED");
        return problem;
    }

    @ExceptionHandler(LedgerRejectedException.class)
    ProblemDetail handleLedgerRejected(LedgerRejectedException ex) {
        String detail = switch (ex.getCode()) {
            case "INSUFFICIENT_FUNDS" -> "Your balance is too low for this amount plus the ₦25 fee";
            case "TRANSFER_LIMIT_EXCEEDED" -> "This amount is above the maximum for a single transfer";
            case "ACCOUNT_NOT_ACTIVE" -> "This wallet cannot send money right now";
            default -> "The transfer was rejected";
        };
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, detail);
        problem.setTitle("Transfer rejected");
        problem.setProperty("code", ex.getCode());
        return problem;
    }

    @ExceptionHandler(TransferLimitExceededException.class)
    ProblemDetail handleTransferLimitExceeded(TransferLimitExceededException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage());
        problem.setTitle("Transfer limit exceeded");
        problem.setProperty("code", ex.getCode());
        problem.setProperty("limit", ex.getLimit().toPlainString());
        return problem;
    }

    @ExceptionHandler(TierRequestNotFoundException.class)
    ProblemDetail handleTierRequestNotFound(TierRequestNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Tier change request not found");
        problem.setProperty("code", "TIER_REQUEST_NOT_FOUND");
        return problem;
    }

    @ExceptionHandler(RequestAlreadyPendingException.class)
    ProblemDetail handleRequestAlreadyPending(RequestAlreadyPendingException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Request already pending");
        problem.setProperty("code", "REQUEST_ALREADY_PENDING");
        return problem;
    }

    @ExceptionHandler(RequestAlreadyDecidedException.class)
    ProblemDetail handleRequestAlreadyDecided(RequestAlreadyDecidedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Request already decided");
        problem.setProperty("code", "REQUEST_ALREADY_DECIDED");
        return problem;
    }

    @ExceptionHandler(CannotApproveOwnRequestException.class)
    ProblemDetail handleCannotApproveOwnRequest(CannotApproveOwnRequestException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        problem.setTitle("Four-eyes rule");
        problem.setProperty("code", "CANNOT_APPROVE_OWN_REQUEST");
        return problem;
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail handleConcurrentUpdate(ObjectOptimisticLockingFailureException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Someone else changed this at the same moment. Reload and try again.");
        problem.setTitle("Concurrent update");
        problem.setProperty("code", "CONCURRENT_UPDATE");
        return problem;
    }

    @ExceptionHandler(PaymentNotFoundException.class)
    ProblemDetail handlePaymentNotFound(PaymentNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Payment not found");
        problem.setProperty("code", "PAYMENT_NOT_FOUND");
        return problem;
    }

    @ExceptionHandler(IllegalPaymentTransitionException.class)
    ProblemDetail handleIllegalPaymentTransition(IllegalPaymentTransitionException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Illegal payment transition");
        problem.setProperty("code", "ILLEGAL_PAYMENT_TRANSITION");
        return problem;
    }

    @ExceptionHandler(InvalidIdempotencyKeyException.class)
    ProblemDetail handleInvalidIdempotencyKey(InvalidIdempotencyKeyException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid Idempotency-Key");
        problem.setProperty("code", "INVALID_IDEMPOTENCY_KEY");
        return problem;
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail handleAuthenticationFailed(AuthenticationException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                "Email or password is incorrect");
        problem.setTitle("Invalid credentials");
        problem.setProperty("code", "INVALID_CREDENTIALS");
        return problem;
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    ProblemDetail handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Invalid refresh token");
        problem.setProperty("code", "INVALID_REFRESH_TOKEN");
        return problem;
    }

    @ExceptionHandler(PaymentProviderUnavailableException.class)
    ResponseEntity<ProblemDetail> handlePaymentProviderUnavailable(PaymentProviderUnavailableException ex) {
        log.warn("Payment provider unavailable: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "Card payments are temporarily unavailable. Please try again shortly.");
        problem.setTitle("Payment provider unavailable");
        problem.setProperty("code", "PAYMENT_PROVIDER_UNAVAILABLE");
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "30")
                .body(problem);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        List<FieldViolation> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldViolation(error.getField(), error.getDefaultMessage()))
                .toList();

        ProblemDetail problem = ex.getBody();
        problem.setTitle("Validation failed");
        problem.setDetail("One or more fields are invalid");
        problem.setProperty("code", "VALIDATION_FAILED");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    record FieldViolation(String field, String message) {
    }
}
