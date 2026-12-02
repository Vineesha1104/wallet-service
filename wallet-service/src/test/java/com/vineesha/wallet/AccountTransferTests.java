package com.vineesha.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vineesha.wallet.model.Account;
import com.vineesha.wallet.service.AccountService;
import com.vineesha.wallet.service.InsufficientFundsException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import java.util.concurrent.atomic.AtomicLong;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/test-wallet.db")
@AutoConfigureMockMvc
class AccountTransferTests {
	private static final AtomicLong ACCOUNT_IDS = new AtomicLong(System.currentTimeMillis() * 1_000);

	@Autowired
	private AccountService accountService;

	@Autowired
	private MockMvc mockMvc;

	@Test
	void transfersFundsBetweenAccounts() {
		Account sender = createAccount(1_000);
		Account recipient = createAccount(0);

		accountService.transfer(sender.getId(), recipient.getId(), 350);

		assertThat(accountService.getBalance(sender.getId()).getBalancePaise()).isEqualTo(650);
		assertThat(accountService.getBalance(recipient.getId()).getBalancePaise()).isEqualTo(350);
	}

	@Test
	void refusesTransferWhenSenderHasInsufficientFunds() {
		Account sender = createAccount(100);
		Account recipient = createAccount(0);

		assertThatThrownBy(() -> accountService.transfer(sender.getId(), recipient.getId(), 101))
				.isInstanceOf(InsufficientFundsException.class);

		assertThat(accountService.getBalance(sender.getId()).getBalancePaise()).isEqualTo(100);
		assertThat(accountService.getBalance(recipient.getId()).getBalancePaise()).isZero();
	}

	private Account createAccount(long balancePaise) {
		return accountService.createAccount(ACCOUNT_IDS.incrementAndGet(), balancePaise);
	}

	@Test
	void createsAndRetrievesAccountWithSuppliedIdAndBalance() {
		long accountId = ACCOUNT_IDS.incrementAndGet();

		Account created = accountService.createAccount(accountId, 725);

		assertThat(created.getId()).isEqualTo(accountId);
		assertThat(accountService.getBalance(accountId).getBalancePaise()).isEqualTo(725);
		assertThat(accountService.getAccounts()).extracting(Account::getId).contains(accountId);
	}

	@Test
	void accountEndpointsCreateReadAndListAccounts() throws Exception {
		long accountId = ACCOUNT_IDS.incrementAndGet();
		String request = "{\"accountId\":" + accountId + ",\"balancePaise\":725}";

		mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(request))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.accountId").value(accountId))
				.andExpect(jsonPath("$.balancePaise").value(725));

		mockMvc.perform(get("/accounts/{accountId}", accountId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accountId").value(accountId))
				.andExpect(jsonPath("$.balancePaise").value(725));

		mockMvc.perform(get("/accounts"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"accountId\":" + accountId)));
	}

	@Test
	void accountEndpointRejectsDuplicateIds() throws Exception {
		long accountId = ACCOUNT_IDS.incrementAndGet();
		String request = "{\"accountId\":" + accountId + ",\"balancePaise\":0}";

		mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(request))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/accounts").contentType(MediaType.APPLICATION_JSON).content(request))
				.andExpect(status().isConflict());
	}

	@Test
	void repeatedIdempotencyKeyAppliesTransferOnlyOnce() {
		Account sender = createAccount(600);
		Account recipient = createAccount(0);

		AccountService.TransferResult first = accountService.transfer(
				sender.getId(), recipient.getId(), 200, "transfer-retry-" + sender.getId());
		AccountService.TransferResult retry = accountService.transfer(
				sender.getId(), recipient.getId(), 200, "transfer-retry-" + sender.getId());

		assertThat(retry).isEqualTo(first);
		assertThat(accountService.getBalance(sender.getId()).getBalancePaise()).isEqualTo(400);
		assertThat(accountService.getBalance(recipient.getId()).getBalancePaise()).isEqualTo(200);
	}

	@Test
	void concurrentTransfersPreserveTotalBalanceAndPreventOverdraft() throws Exception {
		Account sender = createAccount(1_000);
		Account recipient = createAccount(0);
		int requestCount = 10;
		ExecutorService executor = Executors.newFixedThreadPool(requestCount);
		CountDownLatch ready = new CountDownLatch(requestCount);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Boolean>> results = new ArrayList<>();

		try {
			for (int i = 0; i < requestCount; i++) {
				results.add(executor.submit(() -> {
					ready.countDown();
					if (!start.await(5, TimeUnit.SECONDS)) {
						throw new IllegalStateException("Timed out waiting for concurrent transfer start");
					}
					try {
						accountService.transfer(sender.getId(), recipient.getId(), 200);
						return true;
					}
					catch (InsufficientFundsException exception) {
						return false;
					}
				}));
			}

			assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
			start.countDown();
			long successfulTransfers = 0;
			for (Future<Boolean> result : results) {
				if (result.get(15, TimeUnit.SECONDS)) {
					successfulTransfers++;
				}
			}

			assertThat(successfulTransfers).isEqualTo(5);
			long senderBalance = accountService.getBalance(sender.getId()).getBalancePaise();
			long recipientBalance = accountService.getBalance(recipient.getId()).getBalancePaise();
			assertThat(senderBalance).isZero();
			assertThat(recipientBalance).isEqualTo(1_000);
			assertThat(senderBalance + recipientBalance).isEqualTo(1_000);
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void concurrentRetriesWithSameIdempotencyKeyTransferOnlyOnce() throws Exception {
		Account sender = createAccount(200);
		Account recipient = createAccount(0);
		String idempotencyKey = "concurrent-retry-" + sender.getId();
		int requestCount = 8;
		ExecutorService executor = Executors.newFixedThreadPool(requestCount);
		CountDownLatch ready = new CountDownLatch(requestCount);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<AccountService.TransferResult>> results = new ArrayList<>();

		try {
			for (int i = 0; i < requestCount; i++) {
				results.add(executor.submit(() -> {
					ready.countDown();
					if (!start.await(5, TimeUnit.SECONDS)) {
						throw new IllegalStateException("Timed out waiting for concurrent retry start");
					}
					return accountService.transfer(sender.getId(), recipient.getId(), 200, idempotencyKey);
				}));
			}

			assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
			start.countDown();
			AccountService.TransferResult original = results.getFirst().get(15, TimeUnit.SECONDS);
			for (Future<AccountService.TransferResult> result : results) {
				assertThat(result.get(15, TimeUnit.SECONDS)).isEqualTo(original);
			}
			assertThat(accountService.getBalance(sender.getId()).getBalancePaise()).isZero();
			assertThat(accountService.getBalance(recipient.getId()).getBalancePaise()).isEqualTo(200);
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	void transferEndpointReplaysRequestWithIdempotencyKey() throws Exception {
		Account sender = createAccount(500);
		Account recipient = createAccount(0);
		String request = "{\"fromAccountId\":" + sender.getId() + ",\"toAccountId\":"
				+ recipient.getId() + ",\"amountPaise\":200}";
		String key = "http-retry-" + sender.getId();

		String firstResponse = mockMvc.perform(post("/transfers")
				.header("Idempotency-Key", key)
				.contentType(MediaType.APPLICATION_JSON)
				.content(request))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();

		mockMvc.perform(post("/transfers")
				.header("Idempotency-Key", key)
				.contentType(MediaType.APPLICATION_JSON)
				.content(request))
				.andExpect(status().isOk())
				.andExpect(content().string(firstResponse));

		assertThat(accountService.getBalance(sender.getId()).getBalancePaise()).isEqualTo(300);
		assertThat(accountService.getBalance(recipient.getId()).getBalancePaise()).isEqualTo(200);
	}
}
