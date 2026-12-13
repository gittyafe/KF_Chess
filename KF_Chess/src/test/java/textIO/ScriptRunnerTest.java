package textIO;

import org.example.controllers.LocalController;
import org.example.textIO.ScriptRunner;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScriptRunnerTest {

    @Mock
    private LocalController mockController;

    @InjectMocks
    private ScriptRunner scriptRunner;

    @Test
    @DisplayName("ScriptRunner lifecycle should transition from reading board to correctly delegating controller commands")
    void handleInputLine_FullScriptFlow_DelegatesToController() {
        scriptRunner.handleInputLine("Board:");
        scriptRunner.handleInputLine("wK .");
        scriptRunner.handleInputLine(".  bP");

        scriptRunner.handleInputLine("Commands:");

        ReflectionTestUtils.setField(scriptRunner, "controller", mockController);

        scriptRunner.handleInputLine("click 100 150");
        scriptRunner.handleInputLine("wait 500");
        scriptRunner.handleInputLine("jump 0 50");

        verify(mockController).click(100, 150);
        verify(mockController).wait_(500L);
        verify(mockController).jump(0, 50);
    }
}
