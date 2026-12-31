package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

class ApiErrorsTest {
    private final ApiErrors errors = new ApiErrors();

    @Test
    void anErrorKeepsItsStatusAndMessage() {
        var reply = errors.api(ApiException.notFound("This vehicle"));
        assertThat(reply.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(reply.getBody().getDetail()).isEqualTo("This vehicle was not found.");
        assertThat(ApiException.badRequest("x").status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ApiException.conflict("x").status()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(ApiException.tooMany("x").status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void aFormNamesEachMistakeOnce() {
        var wrong = mock(MethodArgumentNotValidException.class);
        when(wrong.getAllErrors()).thenReturn(List.of(new ObjectError("f", "Enter your name."), new ObjectError("f", "Enter your city."),
                new ObjectError("f", "Enter your name.")));
        assertThat(errors.invalid(wrong).getDetail()).isEqualTo("Enter your name. Enter your city.");
    }

    @Test
    void aHugePhotoIsExplained() {
        var reply = errors.tooBig(new MaxUploadSizeExceededException(3));
        assertThat(reply.getStatus()).isEqualTo(413);
        assertThat(reply.getDetail()).contains("3 MB");
    }
}
