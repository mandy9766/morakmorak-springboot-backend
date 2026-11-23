package com.ssafy.nanum.post.repository;

import com.ssafy.nanum.post.domain.Post;

public class PostSearchCondition {

	private Post.TradeType tradeType;
	private Post.Status status;
	private String category;
	private String location;
	private String keyword;
	private String sort;
	private int limit = 20;
	private int offset = 0;

	public static PostSearchCondition of(Post.TradeType tradeType, String category, String location, String keyword,
		String sort, int page, int size) {
		PostSearchCondition condition = new PostSearchCondition();
		condition.tradeType = tradeType;
		condition.status = Post.Status.OPEN;
		condition.category = category;
		condition.location = location;
		condition.keyword = keyword;
		condition.sort = sort;
		condition.limit = Math.max(1, Math.min(size, 50));
		condition.offset = Math.max(0, page) * condition.limit;
		return condition;
	}

	// 찜 목록은 상태와 무관하게 추적 가능해야 한다 — status 고정 없이 조회(DELETED/HIDDEN 제외는 쿼리에서 처리)
	public static PostSearchCondition forFavorites(Post.TradeType tradeType, String category, String location,
		String keyword, String sort, int page, int size) {
		PostSearchCondition condition = of(tradeType, category, location, keyword, sort, page, size);
		condition.status = null;
		return condition;
	}

	public Post.TradeType getTradeType() {
		return tradeType;
	}

	public void setTradeType(Post.TradeType tradeType) {
		this.tradeType = tradeType;
	}

	public Post.Status getStatus() {
		return status;
	}

	public void setStatus(Post.Status status) {
		this.status = status;
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public String getLocation() {
		return location;
	}

	public void setLocation(String location) {
		this.location = location;
	}

	public String getKeyword() {
		return keyword;
	}

	public void setKeyword(String keyword) {
		this.keyword = keyword;
	}

	public String getSort() {
		return sort;
	}

	public void setSort(String sort) {
		this.sort = sort;
	}

	public int getLimit() {
		return limit;
	}

	public void setLimit(int limit) {
		this.limit = limit;
	}

	public int getOffset() {
		return offset;
	}

	public void setOffset(int offset) {
		this.offset = offset;
	}
}
