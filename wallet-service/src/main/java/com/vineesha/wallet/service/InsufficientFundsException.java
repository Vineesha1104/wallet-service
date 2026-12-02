package com.vineesha.wallet.service;

public class InsufficientFundsException extends RuntimeException {

	public InsufficientFundsException() {
		super("Insufficient funds");
	}
}
