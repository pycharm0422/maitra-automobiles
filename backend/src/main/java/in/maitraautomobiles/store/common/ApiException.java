package in.maitraautomobiles.store.common;

import org.springframework.http.HttpStatus;

/** An error whose message is safe and useful to show to the customer. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    /** Gives the HTTP status that the browser gets. */
    public HttpStatus status() {
        return status;
    }

    /** Makes a "404 not found" error. */
    public static ApiException notFound(String what) {
        return new ApiException(HttpStatus.NOT_FOUND, what + " was not found.");
    }

    /** Makes a "400 bad request" error, for something that the visitor can correct. */
    public static ApiException badRequest(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    /** Makes a "409 conflict" error, for something that is no longer possible. */
    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }

    /** Makes a "429 too many requests" error. */
    public static ApiException tooMany(String message) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, message);
    }
}
