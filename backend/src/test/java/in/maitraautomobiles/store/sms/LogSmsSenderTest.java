package in.maitraautomobiles.store.sms;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class LogSmsSenderTest {
    @Test
    void theMessageIsInTheLog(CapturedOutput log) {
        new LogSmsSender().send("+919876543210", "123456 is your code");
        assertThat(log).contains("SMS to +919876543210", "123456 is your code");
    }
}
