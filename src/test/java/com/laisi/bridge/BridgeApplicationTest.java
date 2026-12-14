package com.laisi.bridge;

import com.laisi.bridge.config.BridgeProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证协作服务启动时能够绑定仓库配置。
 */
@SpringBootTest(properties = {
    "bridge.repositories[0].id=legacy",
    "bridge.repositories[0].local-path=/Users/young/idea/ls/healthTracker"
})
@TestExecutionListeners(
    listeners = DependencyInjectionTestExecutionListener.class,
    mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS
)
class BridgeApplicationTest {

    /**
     * 待验证的协作服务配置。
     */
    @Autowired
    private BridgeProperties bridgeProperties;

    /**
     * 验证仓库标识和本地路径可从 Spring 配置中绑定。
     */
    @Test
    void 应绑定仓库配置() {
        assertThat(bridgeProperties.getRepositories()).hasSize(1);
        assertThat(bridgeProperties.getRepositories().get(0).getId()).isEqualTo("legacy");
    }
}
