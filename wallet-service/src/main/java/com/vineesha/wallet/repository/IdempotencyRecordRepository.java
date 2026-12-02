package com.vineesha.wallet.repository;

import com.vineesha.wallet.model.IdempotencyRecord;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, String> {

	@Modifying
	@Query(value = "insert or ignore into transfer_idempotency "
			+ "(idempotency_key, from_account_id, to_account_id, amount_paise, from_balance_paise, to_balance_paise) "
			+ "values (:key, :fromId, :toId, :amount, 0, 0)", nativeQuery = true)
	int reserve(@Param("key") String key, @Param("fromId") long fromAccountId,
			@Param("toId") long toAccountId, @Param("amount") long amountPaise);

	@Modifying
	@Query("update IdempotencyRecord r set r.fromBalancePaise = :fromBalance, "
			+ "r.toBalancePaise = :toBalance where r.idempotencyKey = :key")
	int storeResult(@Param("key") String key, @Param("fromBalance") long fromBalancePaise,
			@Param("toBalance") long toBalancePaise);
}
