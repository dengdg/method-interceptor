package com.zach.agent.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zach.config.InterceptorConfig;
import com.zach.config.MatchType;
import com.zach.config.ParamMatcher;
import net.bytebuddy.description.type.TypeDescription;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.matcher.ElementMatchers;

import java.util.List;

public class AgentUtils {

    /**
     * Json转换器Mapper
     */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();


    /**
     * 通配符匹配（* 匹配任意字符）
     */
    public static boolean matchPattern(String actual, String pattern) {
        if (pattern == null || "*".equals(pattern)) {
            return true;
        }
        String regex = pattern.replace("*", ".*");
        return actual.matches(regex);
    }

    /**
     * 参数匹配
     */
    public static boolean matchParams(Object[] args, List<ParamMatcher> matchers) {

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


    // ==================== 类型安全转换工具 ====================
    public static Object convertToType(Object value, Class<?> targetType) {

        if (value == null) {
            return targetType.isPrimitive() ? null : null;
        }

        // 直接兼容
        if (targetType.isAssignableFrom(value.getClass())) {
            return value;
        }

        // 基本类型 & 包装类处理
        String targetName = targetType.getName();
        String stringValue = value.toString();

        try {
            if (targetType == String.class) {
                return stringValue;
            } else if (targetType == int.class || targetType == Integer.class) {
                return Integer.valueOf(stringValue);
            } else if (targetType == long.class || targetType == Long.class) {
                return Long.valueOf(stringValue);
            } else if (targetType == boolean.class || targetType == Boolean.class) {
                return Boolean.valueOf(stringValue);
            } else if (targetType == double.class || targetType == Double.class) {
                return Double.valueOf(stringValue);
            } else if (targetType == float.class || targetType == Float.class) {
                return Float.valueOf(stringValue);
            }

            // 可扩展其他类型（如 BigDecimal、LocalDateTime 等）

        } catch (NumberFormatException ignored) {
            return null;
        }

        // 其他对象类型（如 JSON 反序列化）可在此扩展
        // 对象类型（JSON 反序列化） // 无法转换
        try {
            return OBJECT_MAPPER.readValue(value.toString(), targetType);
        } catch (JsonProcessingException e) {
            // throw new RuntimeException(e);
            System.err.println(e.getMessage());
            return null;
        }
    }

    /**
     * 是否匹配
     *
     * @param className  类名
     * @param methodName 方法名
     * @param args       参数
     * @return {@link InterceptorConfig} 返回找到的配置
     */
    public static InterceptorConfig isMatch(String className, String methodName, Object[] args,
                                            List<InterceptorConfig> configs) {

        System.out.println(StrUtil.format("====isMatch Configs: {}", configs));

        // 匹配拦截规则
        for (InterceptorConfig config : configs) {

            if (!config.isEnabled()) {

                System.out.println(StrUtil.format("====isMatch isEnabled: {}", !config.isEnabled()));

                continue;
            }

            // 1. 匹配类名和方法名
            if (!AgentUtils.matchPattern(className, config.getTargetClass()) ||
                    !AgentUtils.matchPattern(methodName, config.getTargetMethod())) {

                System.out.println(StrUtil.format("====匹配类名和方法名 ", "continue)"));

                continue;
            }

            // 2. 匹配参数（如果配置了参数规则）
            if (config.getParamMatchers() != null && !AgentUtils.matchParams(args,
                    config.getParamMatchers())) {

                System.out.println(StrUtil.format("====匹配参数（如果配置了参数规则） ", "continue)"));

                continue;
            }

            return config;
        }

        return null;
    }

    /**
     * 获取返回接口
     *
     * @param className  类名
     * @param methodName 方法名
     * @param args       参数
     * @param configs    配置信息
     * @param returnType 返回值类型
     * @return mock返回值
     */
    public static Object getMockResult(String className, String methodName, Object[] args,
                                       List<InterceptorConfig> configs, Class<?> returnType) {

        InterceptorConfig interceptorConfig = isMatch(className, methodName, args, configs);
        System.out.println(StrUtil.format("====getMockResult interceptorConfig: {}", JSONUtil.toJsonStr(interceptorConfig)));
        if (interceptorConfig == null) {
            return null;
        }

        // 3. 匹配成功，返回 Mock 数据
        return AgentUtils.convertToType(interceptorConfig.getMockResult(), returnType);
    }


    public static Class<?> getPrimitiveType(String returnTypeName) {
        return switch (returnTypeName) {
            case "boolean" -> boolean.class;
            case "byte" -> byte.class;
            case "char" -> char.class;
            case "short" -> short.class;
            case "int" -> int.class;
            case "long" -> long.class;
            case "float" -> float.class;
            case "double" -> double.class;
            case "void" -> void.class;
            default -> {
                try {
                    yield Class.forName(returnTypeName);
                } catch (ClassNotFoundException e) {
                    System.err.println("无法加载返回类型类: " + returnTypeName);
                    e.printStackTrace();
                    yield null;

                }
            }
        };
    }

    /**
     * 忽略类
     *
     * @return {@link ElementMatcher}
     */
    public static ElementMatcher<? super TypeDescription> ignore() {
        // return ElementMatchers.isEnum()
        //         .or(ElementMatchers.isAnnotation())
        //         .or(ElementMatchers.isInterface())
        //         .or(ElementMatchers.nameStartsWith("java."))
        //         .or(ElementMatchers.nameStartsWith("javax."))
        //         .or(ElementMatchers.nameStartsWith("sun."));
        return ElementMatchers.isEnum()
                .or(ElementMatchers.isAnnotation())
                .or(ElementMatchers.isInterface())
                .or(ElementMatchers.nameStartsWith("java."))
                .or(ElementMatchers.nameStartsWith("javax."))
                .or(ElementMatchers.nameStartsWith("sun."))
                .or(ElementMatchers.nameStartsWith("com.sun."))
                // ← 关键！
                .or(ElementMatchers.nameStartsWith("jdk."))
                // 可选
                .or(ElementMatchers.nameStartsWith("oracle."))
                // CGLIB
                .or(ElementMatchers.nameContains("$$"))
                // JDK Proxy
                .or(ElementMatchers.nameContains("$Proxy$"))
                // 反射 accessor
                .or(ElementMatchers.nameContains("$Access"))
                // 动态生成类
                .or(ElementMatchers.nameContains("$Generated"))
                // 如 GeneratedMethodAccessor12
                .or(ElementMatchers.nameMatches(".*\\$[0-9]+.*"));
    }

}
