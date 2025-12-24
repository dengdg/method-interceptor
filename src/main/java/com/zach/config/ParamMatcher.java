package com.zach.config;


import java.io.Serializable;

/**
 * 参数匹配
 *
 * @author zach_salt
 */
public class ParamMatcher implements Serializable {
    // 实现Serializable

    // 参数索引（从 0 开始）
    private int paramIndex;
    // 匹配值（支持基本类型、字符串）
    private String matchValue;
    // 匹配方式（EQUALS/STARTS_WITH/ENDS_WITH/CONTAINS）
    private MatchType matchType = MatchType.EQUALS;

    public int getParamIndex() {
        return paramIndex;
    }

    public void setParamIndex(int paramIndex) {
        this.paramIndex = paramIndex;
    }

    public String getMatchValue() {
        return matchValue;
    }

    public void setMatchValue(String matchValue) {
        this.matchValue = matchValue;
    }

    public MatchType getMatchType() {
        return matchType;
    }

    public void setMatchType(MatchType matchType) {
        this.matchType = matchType;
    }
}