package in.maitraautomobiles.store.common;

import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

@RestControllerAdvice
class ApiErrors {
    /** Answers with the error's own status and message. */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> api(ApiException e) {
        return ResponseEntity.status(e.status()).body(ProblemDetail.forStatusAndDetail(e.status(), e.getMessage()));
    }

    /** Answers a form that has mistakes with the message of each one. */
    @ExceptionHandler
    ProblemDetail invalid(MethodArgumentNotValidException e) {
        String detail = e.getAllErrors().stream().map(x -> x.getDefaultMessage()).distinct()
                .collect(Collectors.joining(" "));
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
    }

    /** Answers when a photo is larger than the server accepts. */
    @ExceptionHandler
    ProblemDetail tooBig(MaxUploadSizeExceededException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, "Photos can be up to 3 MB each.");
    }
}
