import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.ConnectException;
import java.net.Socket;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public class ClosedPortsE2ETest {

    /** The services don't check logins themselves, so only the gateway may reach them. */
    @ParameterizedTest
    @ValueSource(ints = {4000, 4001, 4002, 9001})
    public void shouldNotReachServicesWithoutTheGateway(int port) {
        assertThrows(ConnectException.class, () -> new Socket("localhost", port).close());
    }
}
