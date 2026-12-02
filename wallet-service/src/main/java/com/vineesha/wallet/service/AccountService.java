package com.vineesha.wallet.service;

import com.vineesha.wallet.model.Account;
import com.vineesha.wallet.model.IdempotencyRecord;
import com.vineesha.wallet.repository.AccountRepository;
import com.vineesha.wallet.repository.IdempotencyRecordRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class AccountService {

	private final AccountRepository accounts;
	private final IdempotencyRecordRepository idempotencyRecords;

	public AccountService(AccountRepository accounts, IdempotencyRecordRepository idempotencyRecords) {
		this.accounts = accounts;
		this.idempotencyRecords = idempotencyRecords;
	}

	public Account createAccount(long accountId, long initialBalancePaise) {
		if (accountId <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Account ID must be greater than zero");
		}
		if (initialBalancePaise < 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Initial balance cannot be negative");
		}
		if (accounts.existsById(accountId)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Account ID already exists");
		}
		return accounts.save(new Account(accountId, initialBalancePaise));
	}

	public Account deposit(long accountId, long amountPaise) {
		validateAmount(amountPaise);
		Account account = getAccount(accountId);
		account.credit(amountPaise);
		return account;
	}

	public TransferResult transfer(long fromAccountId, long toAccountId, long amountPaise) {
		return transfer(fromAccountId, toAccountId, amountPaise, null);
	}

	public TransferResult transfer(long fromAccountId, long toAccountId, long amountPaise, String idempotencyKey) {
		validateAmount(amountPaise);
		validateIdempotencyKey(idempotencyKey);
		if (fromAccountId == toAccountId) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination must differ");
		}

		if (idempotencyKey != null) {
			if (idempotencyRecords.reserve(idempotencyKey, fromAccountId, toAccountId, amountPaise) == 0) {
				IdempotencyRecord previous = idempotencyRecords.findById(idempotencyKey)
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Could not reserve idempotency key"));

				if (previous.getFromAccountId() != fromAccountId || previous.getToAccountId() != toAccountId || previous.getAmountPaise() != amountPaise) {
					throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency key was already used for a different transfer");
				}
				return new TransferResult(fromAccountId, previous.getFromBalancePaise(),
						toAccountId, previous.getToBalancePaise());
			}
		}

		if (accounts.debitIfSufficient(fromAccountId, amountPaise) == 0) {
			if (!accounts.existsById(fromAccountId)) {
				throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
			}
			throw new InsufficientFundsException();
		}
		long maximumBalanceMinusAmount = Long.MAX_VALUE - amountPaise;
		if (accounts.creditUnlessOverflow(toAccountId, amountPaise, maximumBalanceMinusAmount) == 0) {
			if (!accounts.existsById(toAccountId)) {
				throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
			}
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Destination balance would overflow");
		}

		Account from = getAccount(fromAccountId);
		Account to = getAccount(toAccountId);
		if (idempotencyKey != null) {
			idempotencyRecords.storeResult(idempotencyKey, from.getBalancePaise(), to.getBalancePaise());
		}
		return new TransferResult(fromAccountId, from.getBalancePaise(), toAccountId, to.getBalancePaise());
	}

	@Transactional(readOnly = true)
	public Account getBalance(long accountId) {
		return getAccount(accountId);
	}

	@Transactional(readOnly = true)
	public List<Account> getAccounts() {
		return accounts.findAll();
	}

	private Account getAccount(long accountId) {
		return accounts.findById(accountId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
	}

	private void validateAmount(long amountPaise) {
		if (amountPaise <= 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero");
		}
	}

	private void validateIdempotencyKey(String idempotencyKey) {
		if (idempotencyKey != null && (idempotencyKey.isBlank() || idempotencyKey.length() > 128)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Idempotency-Key must contain between 1 and 128 characters");
		}
	}

	public record TransferResult(long fromAccountId, long fromBalancePaise,
			long toAccountId, long toBalancePaise) {
	}
}
