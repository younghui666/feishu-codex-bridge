package com.laisi.bridge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 协作服务的基础配置，仅维护允许由服务管理的代码仓库清单。
 */
@ConfigurationProperties(prefix = "bridge")
public class BridgeProperties {

    /** 允许协作服务管理的代码仓库。 */
    private List<RepositoryProperties> repositories = new ArrayList<>();

    /** 允许执行任务审批操作的飞书用户 Open ID 列表。 */
    private List<String> approverOpenIds = new ArrayList<>();

    /**
     * 返回允许协作服务管理的代码仓库。
     *
     * @return 仓库配置列表
     */
    public List<RepositoryProperties> getRepositories() {
        return repositories;
    }

    /**
     * 设置允许协作服务管理的代码仓库。
     *
     * @param repositories 仓库配置列表
     */
    public void setRepositories(List<RepositoryProperties> repositories) {
        this.repositories = repositories;
    }

    /**
     * 返回允许执行任务审批操作的飞书用户 Open ID 列表。
     *
     * @return 审批人 Open ID 列表
     */
    public List<String> getApproverOpenIds() {
        return approverOpenIds;
    }

    /**
     * 设置允许执行任务审批操作的飞书用户 Open ID 列表。
     *
     * @param approverOpenIds 审批人 Open ID 列表
     */
    public void setApproverOpenIds(List<String> approverOpenIds) {
        this.approverOpenIds = approverOpenIds;
    }

    /**
     * 单个受管仓库的配置，不包含访问令牌等敏感信息。
     */
    public static class RepositoryProperties {

        /** 仓库的稳定业务标识。 */
        private String id;

        /** 仓库在本机上的绝对路径。 */
        private String localPath;

        /**
         * 返回仓库标识。
         *
         * @return 仓库标识
         */
        public String getId() {
            return id;
        }

        /**
         * 设置仓库标识。
         *
         * @param id 仓库标识
         */
        public void setId(String id) {
            this.id = id;
        }

        /**
         * 返回仓库本地绝对路径。
         *
         * @return 仓库本地绝对路径
         */
        public String getLocalPath() {
            return localPath;
        }

        /**
         * 设置仓库本地绝对路径。
         *
         * @param localPath 仓库本地绝对路径
         */
        public void setLocalPath(String localPath) {
            this.localPath = localPath;
        }
    }
}
