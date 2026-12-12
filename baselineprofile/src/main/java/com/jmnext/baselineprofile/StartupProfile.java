package com.jmnext.baselineprofile;

import androidx.benchmark.macro.junit4.BaselineProfileRule;
import androidx.benchmark.macro.MacrobenchmarkScope;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;

/**
 * 采集 JMNeXt 的启动 baseline profile。
 *
 * 只覆盖「回桌面 → 冷启动 → 首屏就绪」这一条路径：baseline profile 的作用范围就是
 * 安装/更新时的那批 AOT 方法，长流程（浏览、下载）属于低频路径，交给 JIT 更划算。
 *
 * 用的是 Java 而不是 Kotlin：此模块只为一个测试存在，省掉 Kotlin 插件与编译步骤。
 */
@RunWith(AndroidJUnit4.class)
public class StartupProfile {
    @Rule
    public final BaselineProfileRule rule = new BaselineProfileRule();

    @Test
    public void startup() {
        rule.collect("com.jmnext.benchmark", new Function1<MacrobenchmarkScope, Unit>() {
            @Override
            public Unit invoke(MacrobenchmarkScope scope) {
                scope.pressHome();
                scope.startActivityAndWait();
                return Unit.INSTANCE;
            }
        });
    }
}
