package com.zach.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zach.config.InterceptorConfig;
import com.zach.config.MatchType;
import com.zach.config.ParamMatcher;
import lombok.Data;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.bytecode.assign.Assigner;

import java.util.List;


/**
 * 拦截器处理返回值的Advice类
 *
 * @author zach_salt
 */
@Data
public class InterceptorAdvice {

    /**
     * Json转换器Mapper
     */
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 规则配置信息
     */
    public static List<InterceptorConfig> configs;

    public static void setConfig(List<InterceptorConfig> configs) {
        InterceptorAdvice.configs = configs;
    }

    /**
     * 方法执行前：控制是否执行原方法
     * <p>
     * // * @param target 实例对象
     *
     * @param className  类名
     * @param methodName 方法名
     * @param args       参数
     * @return true： 需要代理，false: 不需执代理
     * @throws Exception
     */
    @Advice.OnMethodEnter/*(skipOn = Boolean.class)*/
    public static boolean enter(
            // @Advice.This Object target,
            // 目标类名（#t 是类名简写，#m 是方法名简写）
            @Advice.Origin("#t") String className,
            @Advice.Origin("#m") String methodName,
            @Advice.AllArguments Object[] args
    ) {

        System.out.println("【拦截】方法执行前：");
        // System.out.println("【拦截】方法执行前：" + methodName + "，入参：" + (args == null ? "无" : args));

        // // 匹配拦截规则
        // return configs.stream().anyMatch(config -> {
        //     if (!config.isEnabled()) {
        //         System.out.println("------------OnMethodEnter--是否启用-------->: " + false);
        //         return false;
        //     }
        //
        //     // 1. 匹配类名和方法名
        //     if (!matchPattern(className, config.getTargetClass()) ||
        //             !matchPattern(methodName, config.getTargetMethod())) {
        //         System.out.println("------------OnMethodEnter--匹配类名和方法名-------->: " + false);
        //         return false;
        //     }
        //
        //     // 2. 匹配参数（如果配置了参数规则）
        //     if (config.getParamMatchers() != null && !matchParams(args, config.getParamMatchers())) {
        //         System.out.println("------------OnMethodEnter---匹配参数（如果配置了参数规则）------->: " + false);
        //         return false;
        //     }
        //
        //     System.out.println("------------OnMethodEnter---------->: " + true);
        //     // 返回true执行原方法，返回false跳过原方法
        //     return true;
        // });

        // 遍历所有配置规则
        for (InterceptorConfig config : configs) {
            if (!config.isEnabled()) {
                System.out.println("------------OnMethodEnter--是否启用-------->: " + false);
                continue; // 跳过未启用的配置
            }

            // 1. 匹配类名和方法名
            if (!matchPattern(className, config.getTargetClass()) ||
                    !matchPattern(methodName, config.getTargetMethod())) {
                System.out.println("------------OnMethodEnter--匹配类名和方法名-------->: " + false);
                continue;
            }

            // 2. 匹配参数（如果配置了参数规则）
            if (config.getParamMatchers() != null && !matchParams(args, config.getParamMatchers())) {
                System.out.println("------------OnMethodEnter---匹配参数（如果配置了参数规则）------->: " + false);
                continue;
            }

            // 所有条件都匹配成功
            System.out.println("------------OnMethodEnter---------->: " + true);

            // 只要有一个配置匹配成功，就执行原方法
            return true;
        }

        // 所有配置都不匹配
        return false;
    }

    // 有返回值的方法：捕获并传递返回值
    @Advice.OnMethodExit
    public static void exit(
            @Advice.AllArguments Object[] args,
            @Advice.Origin("#t") String className,
            @Advice.Origin("#m") String methodName,
            // 允许修改返回值
            @Advice.Return(readOnly = false,
                    typing = Assigner.Typing.DYNAMIC  // 👈 关键：启用动态类型赋值
            ) Object returnValue
    ) {


        System.out.println("原返回值：" + returnValue);

        // 替换返回值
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
            try {
                returnValue = parseMockResult(config.getMockResult(), config.getResultType());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }

        }

        System.out.println("修改后的返回值：" + returnValue);
    }

    // // void方法：重载避免空指针
    // @Advice.OnMethodExit
    // public static void exit1(
    //         @Advice.Origin String methodName
    // ) {
    //     System.out.println("【拦截】void方法执行后：" + methodName);
    // }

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

    /**
     * 解析 Mock 返回数据（支持基本类型、字符串、JSON 对象）
     */
    public static Object parseMockResult(String mockResult, String resultType) throws Exception {
        if (mockResult == null || resultType == null) {
            return null;
        }

        Class<?> type = Class.forName(resultType);
        // 基本类型处理
        if (type.isPrimitive() || type == String.class) {
            return parsePrimitiveOrString(mockResult, type);
        }
        // 对象类型（JSON 反序列化）
        return OBJECT_MAPPER.readValue(mockResult, type);
    }

    public static Object parsePrimitiveOrString(String value, Class<?> type) {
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