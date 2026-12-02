package com.vineesha.wallet.controller;

import com.vineesha.wallet.service.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TransferController {

	private final AccountService accountService;

	public TransferController(AccountService accountService) {
		this.accountService = accountService;
	}

	@PostMapping("/transfers")
	public TransferResponse transfer(@Valid @RequestBody TransferRequest request,
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey) {
		AccountService.TransferResult result = accountService.transfer(
				request.fromAccountId(), request.toAccountId(), request.amountPaise(), idempotencyKey);
		return new TransferResponse(new AccountController.AccountResponse(result.fromAccountId(), result.fromBalancePaise()),
				new AccountController.AccountResponse(result.toAccountId(), result.toBalancePaise()));
	}

	public record TransferRequest(@NotNull Long fromAccountId, @NotNull Long toAccountId,
			@NotNull @Positive Long amountPaise) {
	}

	public record TransferResponse(AccountController.AccountResponse from,
			AccountController.AccountResponse to) {
	}
}
