package com.zach.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zach.config.InterceptorConfig;
import com.zach.config.MatchType;
import com.zach.config.ParamMatcher;
import net.bytebuddy.implementation.bind.annotation.AllArguments;
import net.bytebuddy.implementation.bind.annotation.Origin;
import net.bytebuddy.implementation.bind.annotation.RuntimeType;
import net.bytebuddy.implementation.bind.annotation.SuperCall;

import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * 方法拦截器，实现匹配逻辑和 Mock 数据返回
 */
public class MethodInterceptor {

    private final List<InterceptorConfig> configs;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MethodInterceptor(List<InterceptorConfig> configs) {
        this.configs = configs;
    }

    /**
     * 拦截目标方法调用
     *
     * @param args     方法参数
     * @param method   目标方法
     * @param callable 原始方法调用（用于不拦截时执行）
     */
    @RuntimeType
    public Object intercept(
            @AllArguments Object[] args,
            @Origin Method method,
            @SuperCall Callable<?> callable
    ) throws Exception {
        // 获取当前类名和方法名
        String className = method.getDeclaringClass().getName();
        String methodName = method.getName();

        // 匹配拦截规则
        for (InterceptorConfig config : configs) {
            if (!config.isEnabled()) {
                continue;
            }

            // 1. 匹配类名和方法名
            if (!matchPattern(className, config.getTargetClass()) ||
                    !matchPattern(methodName, config.getTargetMethod())) {
                continue;
            }

            // 2. 匹配参数（如果配置了参数规则）
            if (config.getParamMatchers() != null && !matchParams(args, config.getParamMatchers())) {
                continue;
            }

            // 3. 匹配成功，返回 Mock 数据
            return parseMockResult(config.getMockResult(), config.getResultType());
        }

        // 无匹配规则，执行原始方法
        return callable.call();
    }

    /**
     * 通配符匹配（* 匹配任意字符）
     */
    private boolean matchPattern(String actual, String pattern) {
        if (pattern == null || "*".equals(pattern)) {
            return true;
        }
        String regex = pattern.replace("*", ".*");
        return actual.matches(regex);
    }

    /**
     * 参数匹配
     */
    private boolean matchParams(Object[] args, List<ParamMatcher> matchers) {
        for (ParamMatcher matcher : matchers) {
            int index = matcher.getParamIndex();
            if (index < 0 || index >= args.length) {
                return false; // 参数索引越界，不匹配
            }

            Object paramValue = args[index];
            String actualValue = paramValue == null ? "" : paramValue.toString();
            String matchValue = matcher.getMatchValue();
            MatchType matchType = matcher.getMatchType();

            // 根据匹配类型判断
            boolean matched = switch (matchType) {
                case EQUALS -> actualValue.equals(matchValue);
                case STARTS_WITH -> actualValue.startsWith(matchValue);
                case ENDS_WITH -> actualValue.endsWith(matchValue);
                case CONTAINS -> actualValue.contains(matchValue);
            };

            if (!matched) {
                return false;
            }
        }
        return true;
    }

    /**
     * 解析 Mock 返回数据（支持基本类型、字符串、JSON 对象）
     */
    private Object parseMockResult(String mockResult, String resultType) throws Exception {
        if (mockResult == null || resultType == null) {
            return null;
        }

        Class<?> type = Class.forName(resultType);
        // 基本类型处理
        if (type.isPrimitive() || type == String.class) {
            return parsePrimitiveOrString(mockResult, type);
        }
        // 对象类型（JSON 反序列化）
        return objectMapper.readValue(mockResult, type);
    }

    private Object parsePrimitiveOrString(String value, Class<?> type) {
        if (type == String.class) {
            return value;
        } else if (type == int.class || type == Integer.class) {
            return Integer.parseInt(value);
        } else if (type == long.class || type == Long.class) {
            return Long.parseLong(value);
        } else if (type == boolean.class || type == Boolean.class) {
            return Boolean.parseBoolean(value);
        } else if (type == double.class || type == Double.class) {
            return Double.parseDouble(value);
        }
        return value;
    }
}