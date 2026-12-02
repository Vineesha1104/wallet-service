package com.vineesha.wallet.repository;

import com.vineesha.wallet.model.Account;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

	@Modifying
	@Query("update Account a set a.balancePaise = a.balancePaise - :amount where a.id = :accountId and a.balancePaise >= :amount")
	int debitIfSufficient(@Param("accountId") long accountId, @Param("amount") long amountPaise);

	@Modifying
	@Query("update Account a set a.balancePaise = a.balancePaise + :amount where a.id = :accountId and a.balancePaise <= :maximumBalanceMinusAmount")
	int creditUnlessOverflow(@Param("accountId") long accountId, @Param("amount") long amountPaise,
			@Param("maximumBalanceMinusAmount") long maximumBalanceMinusAmount);
}
