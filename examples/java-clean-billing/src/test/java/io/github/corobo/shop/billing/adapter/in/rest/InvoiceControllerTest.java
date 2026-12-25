package io.github.corobo.shop.billing.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import io.github.corobo.shop.billing.entity.InvalidValueException;
import io.github.corobo.shop.billing.entity.InvoiceAlreadyPaidException;
import io.github.corobo.shop.billing.entity.InvoiceId;
import io.github.corobo.shop.billing.entity.InvoiceNotFoundException;
import io.github.corobo.shop.billing.usecase.boundary.in.IssueInvoiceUseCase;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceCommand;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceUseCase;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(InvoiceController.class)
class InvoiceControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    IssueInvoiceUseCase issueInvoice;

    @MockitoBean
    PayInvoiceUseCase payInvoice;

    @Test
    void issuesAnInvoice() {
        var id = UUID.randomUUID();
        given(issueInvoice.issue(any())).willReturn(new InvoiceId(id));

        assertThat(mvc.post().uri("/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "amount": 1250, "currency": "EUR"}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/invoices/" + id)
                .bodyJson().extractingPath("$.id").isEqualTo(id.toString());
    }

    @Test
    void answersBadRequestForAnInvalidBody() {
        assertThat(mvc.post().uri("/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                        {"amount": 0, "currency": "euro"}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void answersBadRequestForAnUnknownCurrency() {
        assertThat(mvc.post().uri("/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "amount": 1250, "currency": "XYZ"}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void refusesATextWithTheCharacterZero() {
        assertThat(mvc.post().uri("/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "amount": 1250, "currency": "EU\\u0000R"}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("Failed to read request");
        then(issueInvoice).shouldHaveNoInteractions();
    }

    @Test
    void answersAValueTheModelRefusesAsAProblem() {
        given(issueInvoice.issue(any())).willThrow(new InvalidValueException("an invoice needs an amount"));

        assertThat(mvc.post().uri("/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "amount": 1250, "currency": "EUR"}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("an invoice needs an amount");
    }

    @Test
    void anErrorOfTheServiceIsNotTheClientsFault() {
        given(issueInvoice.issue(any())).willThrow(new IllegalArgumentException("a wrong address"));

        var result = mvc.post().uri("/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                {"customerId": "%s", "amount": 1250, "currency": "EUR"}
                """.formatted(UUID.randomUUID())).exchange();

        assertThat(result.getUnresolvedException()).hasMessageContaining("a wrong address");
    }

    @Test
    void paysAnInvoice() {
        assertThat(mvc.post().uri("/invoices/{id}/payment", UUID.randomUUID()))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void answersNotFoundWhenTheInvoiceDoesNotExist() {
        var id = new InvoiceId(UUID.randomUUID());
        willThrow(new InvoiceNotFoundException(id)).given(payInvoice).pay(new PayInvoiceCommand(id));

        assertThat(mvc.post().uri("/invoices/{id}/payment", id.value()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Invoice not found");
    }

    @Test
    void answersConflictWhenTheInvoiceWasAlreadyPaid() {
        var id = new InvoiceId(UUID.randomUUID());
        willThrow(new InvoiceAlreadyPaidException(id)).given(payInvoice).pay(new PayInvoiceCommand(id));

        assertThat(mvc.post().uri("/invoices/{id}/payment", id.value()))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Invoice already paid");
    }

    @Test
    void paysAnInvoiceForARequestThatAcceptsOnlyJson() {
        assertThat(mvc.post().uri("/invoices/{id}/payment", UUID.randomUUID()).accept(MediaType.APPLICATION_JSON))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void answersConflictAsAProblemToARequestThatAcceptsOnlyJson() {
        var id = new InvoiceId(UUID.randomUUID());
        willThrow(new InvoiceAlreadyPaidException(id)).given(payInvoice).pay(new PayInvoiceCommand(id));

        assertThat(mvc.post().uri("/invoices/{id}/payment", id.value()).accept(MediaType.APPLICATION_JSON))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Invoice already paid");
    }
}
