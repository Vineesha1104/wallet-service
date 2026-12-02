package com.vineesha.wallet.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "transfer_idempotency")
public class IdempotencyRecord {

	@Id
	@Column(name = "idempotency_key", length = 128)
	private String idempotencyKey;

	@Column(nullable = false)
	private long fromAccountId;

	@Column(nullable = false)
	private long toAccountId;

	@Column(nullable = false)
	private long amountPaise;

	@Column(nullable = false)
	private long fromBalancePaise;

	@Column(nullable = false)
	private long toBalancePaise;

	protected IdempotencyRecord() {
	}

	public IdempotencyRecord(String idempotencyKey, long fromAccountId, long toAccountId,
			long amountPaise, long fromBalancePaise, long toBalancePaise) {
		this.idempotencyKey = idempotencyKey;
		this.fromAccountId = fromAccountId;
		this.toAccountId = toAccountId;
		this.amountPaise = amountPaise;
		this.fromBalancePaise = fromBalancePaise;
		this.toBalancePaise = toBalancePaise;
	}

	public long getFromAccountId() {
		return fromAccountId;
	}

	public long getToAccountId() {
		return toAccountId;
	}

	public long getAmountPaise() {
		return amountPaise;
	}

	public long getFromBalancePaise() {
		return fromBalancePaise;
	}

	public long getToBalancePaise() {
		return toBalancePaise;
	}
}
