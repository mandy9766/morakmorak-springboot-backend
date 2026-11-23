package com.ssafy.nanum.member.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Member {

	private Long memberId;
	private String email;
	private String password;
	private String nickname;
	private String profileImageUrl;
	private String paymentCustomerKey;
	private BigDecimal temperature;
	private Role role;
	private Status status;
	private LocalDateTime lastLoginAt;
	private LocalDateTime withdrawnAt;
	private LocalDateTime createdAt;
	private LocalDateTime updatedAt;

	public Member() {
	}

	public static Member createUser(String email, String encodedPassword, String nickname) {
		Member member = new Member();
		member.email = email;
		member.password = encodedPassword;
		member.nickname = nickname;
		member.temperature = BigDecimal.valueOf(36.5);
		member.role = Role.USER;
		member.status = Status.ACTIVE;
		return member;
	}

	public static Member createAdmin(String email, String encodedPassword, String nickname) {
		Member member = createUser(email, encodedPassword, nickname);
		member.role = Role.ADMIN;
		return member;
	}

	public void updateProfile(String nickname, String profileImageUrl) {
		this.nickname = nickname;
		this.profileImageUrl = profileImageUrl;
	}

	public void changeStatus(Status status) {
		this.status = status;
		if (status == Status.WITHDRAWN) {
			this.withdrawnAt = LocalDateTime.now();
		}
	}

	public void recordLogin() {
		this.lastLoginAt = LocalDateTime.now();
	}

	public boolean isActive() {
		return status == Status.ACTIVE;
	}

	public Long getMemberId() {
		return memberId;
	}

	public void setMemberId(Long memberId) {
		this.memberId = memberId;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public String getNickname() {
		return nickname;
	}

	public void setNickname(String nickname) {
		this.nickname = nickname;
	}

	public String getProfileImageUrl() {
		return profileImageUrl;
	}

	public void setProfileImageUrl(String profileImageUrl) {
		this.profileImageUrl = profileImageUrl;
	}

	public String getPaymentCustomerKey() {
		return paymentCustomerKey;
	}

	public void setPaymentCustomerKey(String paymentCustomerKey) {
		this.paymentCustomerKey = paymentCustomerKey;
	}

	public BigDecimal getTemperature() {
		return temperature;
	}

	public void setTemperature(BigDecimal temperature) {
		this.temperature = temperature;
	}

	public Role getRole() {
		return role;
	}

	public void setRole(Role role) {
		this.role = role;
	}

	public Status getStatus() {
		return status;
	}

	public void setStatus(Status status) {
		changeStatus(status);
	}

	public LocalDateTime getLastLoginAt() {
		return lastLoginAt;
	}

	public void setLastLoginAt(LocalDateTime lastLoginAt) {
		this.lastLoginAt = lastLoginAt;
	}

	public LocalDateTime getWithdrawnAt() {
		return withdrawnAt;
	}

	public void setWithdrawnAt(LocalDateTime withdrawnAt) {
		this.withdrawnAt = withdrawnAt;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public enum Role {
		USER,
		ADMIN
	}

	public enum Status {
		ACTIVE,
		SUSPENDED,
		WITHDRAWN
	}
}
