package pt.marazul.support;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;

public final class GbfsSchemas {
    private static final SchemaRegistry REGISTRY = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7);

    private GbfsSchemas() {
    }

    public static List<String> errors(String feed, String json) {
        return schema(feed)
                .validate(json, InputFormat.JSON,
                        context -> context.executionConfig(config -> config.formatAssertionsEnabled(true)))
                .stream()
                .map(Error::toString)
                .toList();
    }

    private static Schema schema(String feed) {
        try (InputStream in = Objects.requireNonNull(
                GbfsSchemas.class.getResourceAsStream("/gbfs/v3.0/" + feed + ".json"), feed)) {
            return REGISTRY.getSchema(in);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
