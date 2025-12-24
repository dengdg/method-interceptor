// com/example/config/InterceptorConfig.java
package com.zach.config;

import cn.hutool.json.JSONUtil;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 拦截规则配置
 */
public class InterceptorConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // 目标类名（全限定名，支持通配符 *）
    private String targetClass;
    // 目标方法名（支持通配符 *）
    private String targetMethod;
    // 参数匹配规则（null 表示不限制参数）
    // @XCollection(elementTypes = ParamMatcher.class, style = XCollection.Style.v2)
    private List<ParamMatcher> paramMatchers;
    // Mock 返回数据（支持基本类型、字符串、JSON 格式对象）
    private String mockResult;
    // 返回数据类型（全限定名，如 java.lang.String）
    private String resultType;
    // 是否启用该规则
    private boolean enabled = true;

    public String getTargetClass() {
        return targetClass;
    }

    public void setTargetClass(String targetClass) {
        this.targetClass = targetClass;
    }

    public String getTargetMethod() {
        return targetMethod;
    }

    public void setTargetMethod(String targetMethod) {
        this.targetMethod = targetMethod;
    }

    public List<ParamMatcher> getParamMatchers() {
        return paramMatchers;
    }

    public void setParamMatchers(List<ParamMatcher> paramMatchers) {
        this.paramMatchers = paramMatchers;
    }

    public String getMockResult() {
        return mockResult;
    }

    public void setMockResult(String mockResult) {
        this.mockResult = mockResult;
    }

    public String getResultType() {
        return resultType;
    }

    public void setResultType(String resultType) {
        this.resultType = resultType;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public String toString() {
        return JSONUtil.toJsonStr(this);
    }
}
