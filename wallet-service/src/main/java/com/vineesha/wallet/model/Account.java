package com.vineesha.wallet.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "accounts")
public class Account {

	@Id
	private Long id;

	@Column(name = "balance_paise", nullable = false)
	private long balancePaise;

	public Account() {
	}

	public Account(long id, long balancePaise) {
		this.id = id;
		this.balancePaise = balancePaise;
	}

	public Long getId() {
		return id;
	}

	public long getBalancePaise() {
		return balancePaise;
	}

	public void credit(long amountPaise) {
		balancePaise = Math.addExact(balancePaise, amountPaise);
	}

	public void debit(long amountPaise) {
		if (balancePaise < amountPaise) {
			throw new IllegalArgumentException("Insufficient funds");
		}
		balancePaise -= amountPaise;
	}
}
