package io.github.sashirestela.openai.domain.response;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sashirestela.cleverclient.client.JavaHttpClientAdapter;
import io.github.sashirestela.openai.SimpleOpenAI;
import io.github.sashirestela.openai.common.content.ImageDetail;
import io.github.sashirestela.openai.domain.DomainTestingHelper;
import io.github.sashirestela.openai.domain.response.Input.Content.ImageInputContent;
import io.github.sashirestela.openai.domain.response.Input.InputMessage;
import io.github.sashirestela.openai.domain.response.Input.MessageRole;
import io.github.sashirestela.openai.test.captors.CapturedValues;
import io.github.sashirestela.slimvalidator.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ImageInputContentTest {

    private final HttpClient httpClient = mock(HttpClient.class);
    private final SimpleOpenAI openAI = SimpleOpenAI.builder()
            .apiKey("apiKey")
            .clientAdapter(new JavaHttpClientAdapter(httpClient))
            .build();

    @Test
    void sendsFileIdWithoutImageUrl() throws IOException {
        DomainTestingHelper.get().mockForObject(httpClient, "src/test/resources/response_create_vision.json");
        var image = ImageInputContent.builder().fileId("file-123").detail(ImageDetail.AUTO).build();
        openAI.responses().create(requestWith(image)).join();

        var request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).sendAsync(request.capture(), any());
        var body = new ObjectMapper().readTree(CapturedValues.getRequestBodyAsString(request));
        var content = body.at("/input/0/content/0");
        assertEquals("input_image", content.path("type").asText());
        assertEquals("auto", content.path("detail").asText());
        assertEquals("file-123", content.path("file_id").asText());
        assertFalse(content.has("image_url"));
    }

    @ParameterizedTest
    @CsvSource({ ",", "'',", ",''", "' ',' '" })
    void rejectsImageWithoutASource(String fileId, String imageUrl) {
        var image = ImageInputContent.builder()
                .fileId(fileId)
                .imageUrl(imageUrl)
                .detail(ImageDetail.AUTO)
                .build();
        assertThrows(ConstraintViolationException.class, () -> openAI.responses().create(requestWith(image)));
        verifyNoInteractions(httpClient);
    }

    private ResponseRequest requestWith(ImageInputContent image) {
        return ResponseRequest.builder()
                .model("gpt-4o-mini")
                .input(List.of(InputMessage.of(List.of(image), MessageRole.USER)))
                .build();
    }

}
