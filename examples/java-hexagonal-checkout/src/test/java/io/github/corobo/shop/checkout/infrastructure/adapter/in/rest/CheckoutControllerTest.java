package io.github.corobo.shop.checkout.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutUseCase;
import io.github.corobo.shop.checkout.domain.CheckoutAlreadyCancelledException;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import io.github.corobo.shop.checkout.domain.InvalidValueException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@WebMvcTest(CheckoutController.class)
class CheckoutControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    PlaceCheckoutUseCase placeCheckout;

    @MockitoBean
    CancelCheckoutUseCase cancelCheckout;

    @Test
    void placesACheckout() {
        var id = CheckoutId.newId();
        given(placeCheckout.place(any())).willReturn(id);

        assertThat(mvc.post().uri("/checkouts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": [
                          {"productId": "%s", "quantity": 2, "unitPriceMinor": 1200, "currency": "EUR"}]}
                        """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/checkouts/" + id.value())
                .bodyJson().extractingPath("$.id").isEqualTo(id.value().toString());
    }

    @Test
    void answersBadRequestForAnInvalidBody() {
        assertThat(mvc.post().uri("/checkouts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": []}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void answersBadRequestWhenTheCheckoutBreaksARuleOfItsValues() {
        given(placeCheckout.place(any())).willThrow(new InvalidValueException(
                "Every line of a checkout is priced in the same currency"));

        assertThat(mvc.post().uri("/checkouts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": [
                          {"productId": "%s", "quantity": 1, "unitPriceMinor": 100, "currency": "EUR"},
                          {"productId": "%s", "quantity": 1, "unitPriceMinor": 100, "currency": "USD"}]}
                        """.formatted(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void refusesATextWithTheCharacterZero() {
        assertThat(cancel(UUID.randomUUID(), "Changed my\\u0000mind"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        then(cancelCheckout).shouldHaveNoInteractions();
    }

    @Test
    void anErrorOfTheServiceIsNotTheClientsFault() {
        var id = CheckoutId.newId();
        willThrow(new IllegalArgumentException("a wrong address")).given(cancelCheckout)
                .cancel(new CancelCheckoutCommand(id, "Changed my mind"));

        assertThat(cancel(id.value(), "Changed my mind").getUnresolvedException())
                .hasMessageContaining("a wrong address");
    }

    @Test
    void cancelsACheckout() {
        assertThat(cancel(UUID.randomUUID(), "Changed my mind")).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void answersNotFoundForAnUnknownCheckout() {
        var id = CheckoutId.newId();
        willThrow(new CheckoutNotFoundException(id)).given(cancelCheckout)
                .cancel(new CancelCheckoutCommand(id, "Changed my mind"));

        assertThat(cancel(id.value(), "Changed my mind"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Checkout not found");
    }

    @Test
    void answersConflictWhenTheCheckoutWasAlreadyCancelled() {
        var id = CheckoutId.newId();
        willThrow(new CheckoutAlreadyCancelledException(id)).given(cancelCheckout)
                .cancel(new CancelCheckoutCommand(id, "Changed my mind"));

        assertThat(cancel(id.value(), "Changed my mind"))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void answersBadRequestForACancellationWithoutAReason() {
        assertThat(cancel(UUID.randomUUID(), ""))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void cancelsACheckoutForARequestThatAcceptsOnlyJson() {
        assertThat(cancelAcceptingOnlyJson(UUID.randomUUID())).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void answersNotFoundAsAProblemToARequestThatAcceptsOnlyJson() {
        var id = CheckoutId.newId();
        willThrow(new CheckoutNotFoundException(id)).given(cancelCheckout)
                .cancel(new CancelCheckoutCommand(id, "Changed my mind"));

        assertThat(cancelAcceptingOnlyJson(id.value()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Checkout not found");
    }

    private MvcTestResult cancelAcceptingOnlyJson(UUID id) {
        return mvc.post().uri("/checkouts/{id}/cancellation", id).accept(MediaType.APPLICATION_JSON)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"reason": "Changed my mind"}
                        """)
                .exchange();
    }

    private MvcTestResult cancel(UUID id, String reason) {
        return mvc.post().uri("/checkouts/{id}/cancellation", id).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"reason": "%s"}
                        """.formatted(reason))
                .exchange();
    }
}
