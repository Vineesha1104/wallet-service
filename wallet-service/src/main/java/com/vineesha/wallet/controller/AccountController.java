package com.vineesha.wallet.controller;

import com.vineesha.wallet.model.Account;
import com.vineesha.wallet.service.AccountService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/accounts")
public class AccountController {

	private final AccountService accountService;

	public AccountController(AccountService accountService) {

		this.accountService = accountService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public AccountResponse createAccount(@Valid @RequestBody CreateAccountRequest request) {
		return AccountResponse.from(accountService.createAccount(request.accountId(), request.balancePaise()));
	}

	@PostMapping("/{accountId}/deposits")
	public AccountResponse deposit(@PathVariable long accountId, @Valid @RequestBody AmountRequest request) {
		return AccountResponse.from(accountService.deposit(accountId, request.amountPaise()));
	}

	@GetMapping("/{accountId}/balance")
	public AccountResponse getBalance(@PathVariable long accountId) {
		return AccountResponse.from(accountService.getBalance(accountId));
	}

	@GetMapping("/{accountId}")
	public AccountResponse getAccount(@PathVariable long accountId) {
		return AccountResponse.from(accountService.getBalance(accountId));
	}

	@GetMapping
	public List<AccountResponse> getAccounts() {
		return accountService.getAccounts().stream().map(AccountResponse::from).toList();
	}

	public record CreateAccountRequest(@NotNull @Positive Long accountId, @NotNull @PositiveOrZero Long balancePaise) {
	}

	public record AmountRequest(@NotNull @Positive Long amountPaise) {
	}

	public record AccountResponse(long accountId, long balancePaise) {
		static AccountResponse from(Account account) {
			return new AccountResponse(account.getId(), account.getBalancePaise());
		}
	}

}
