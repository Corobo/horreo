package io.github.corobo.shop.billing.adapter.in.rest;

import io.github.corobo.shop.billing.adapter.in.rest.api.InvoicesApi;
import io.github.corobo.shop.billing.adapter.in.rest.model.IssueInvoiceRequest;
import io.github.corobo.shop.billing.adapter.in.rest.model.IssuedInvoiceResponse;
import io.github.corobo.shop.billing.entity.InvoiceId;
import io.github.corobo.shop.billing.entity.Money;
import io.github.corobo.shop.billing.usecase.boundary.in.IssueInvoiceCommand;
import io.github.corobo.shop.billing.usecase.boundary.in.IssueInvoiceUseCase;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceCommand;
import io.github.corobo.shop.billing.usecase.boundary.in.PayInvoiceUseCase;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP adapter for invoices: maps requests to the inbound ports and their results to responses.
 */
@RestController
class InvoiceController implements InvoicesApi {

    private final IssueInvoiceUseCase issueInvoice;
    private final PayInvoiceUseCase payInvoice;

    InvoiceController(IssueInvoiceUseCase issueInvoice, PayInvoiceUseCase payInvoice) {
        this.issueInvoice = issueInvoice;
        this.payInvoice = payInvoice;
    }

    @Override
    public ResponseEntity<IssuedInvoiceResponse> issueInvoice(IssueInvoiceRequest request) {
        var id = issueInvoice.issue(toCommand(request));
        return ResponseEntity.created(URI.create("/invoices/" + id.value())).body(new IssuedInvoiceResponse(id.value()));
    }

    @Override
    public ResponseEntity<Void> payInvoice(UUID id) {
        payInvoice.pay(new PayInvoiceCommand(new InvoiceId(id)));
        return ResponseEntity.noContent().build();
    }

    private static IssueInvoiceCommand toCommand(IssueInvoiceRequest request) {
        return new IssueInvoiceCommand(request.customerId(), new Money(request.amount(), request.currency()));
    }
}
