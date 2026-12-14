package ar.edu.austral.grupo10.printscript;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

// Que PrintScript atiende la cola: cada operación, de punta a punta contra un Redis real. Los
// reintentos y las caídas ya los prueba language-core.
//
// Un caso por carpeta en src/test/resources/cases/worker/<caso>/, con input.json (stream y pedido)
// y expected.json (stream y resultado).
//
// El orden de las anotaciones importa: al terminar, primero se cierra el servicio y después Redis.
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "language.worker.enabled=true")
@DirtiesContext
class PrintScriptWorkerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Container @ServiceConnection
    static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired private StringRedisTemplate redis;

    static Stream<Arguments> cases() throws IOException, URISyntaxException {
        Path root = Path.of(PrintScriptWorkerTest.class.getResource("/cases/worker").toURI());
        try (Stream<Path> folders = Files.list(root)) {
            List<Arguments> cases =
                    folders.sorted()
                            .map(folder -> Arguments.of(folder.toFile().getName(), folder))
                            .toList();
            return cases.stream();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void answersTheJobInTheResultsStream(String name, Path folder) throws Exception {
        JsonNode input = JSON.readTree(folder.resolve("input.json").toFile());
        JsonNode expected = JSON.readTree(folder.resolve("expected.json").toFile());
        String results = expected.get("stream").asString();
        redis.delete(results);

        redis.opsForStream()
                .add(
                        input.get("stream").asString(),
                        Map.of("payload", input.get("message").toString()));

        JSONAssert.assertEquals(
                expected.get("message").toString(), firstMessage(results), JSONCompareMode.STRICT);
    }

    private String firstMessage(String stream) {
        List<MapRecord<String, String, String>> records =
                redis.<String, String>opsForStream()
                        .read(
                                StreamReadOptions.empty().count(1).block(Duration.ofSeconds(20)),
                                StreamOffset.create(stream, ReadOffset.from("0")));
        assertNotNull(records);
        return records.getFirst().getValue().get("payload");
    }
}
