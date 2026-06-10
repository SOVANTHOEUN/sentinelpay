package com.sentinelpay.transaction.transaction;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Transactions", description = "Submit payment transactions for risk scoring")
@RestController
@RequestMapping("/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionService service;

    @Operation(
            summary = "Submit a transaction",
            description = "Persists the transaction and publishes it to the scoring pipeline. " +
                          "The score is computed asynchronously — poll the scoring service for the result."
    )
    @ApiResponse(responseCode = "201", description = "Transaction created and queued for scoring")
    @ApiResponse(responseCode = "400", description = "Validation error — check required fields")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Transaction create(@Valid @RequestBody TransactionRequest request) {
        return service.create(request);
    }
}
