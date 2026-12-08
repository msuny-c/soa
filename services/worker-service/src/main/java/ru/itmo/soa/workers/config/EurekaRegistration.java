package ru.itmo.soa.workers.config;

import com.netflix.appinfo.ApplicationInfoManager;
import com.netflix.appinfo.InstanceInfo;
import com.netflix.appinfo.InstanceInfo.InstanceStatus;
import com.netflix.appinfo.MyDataCenterInstanceConfig;
import com.netflix.appinfo.providers.EurekaConfigBasedInstanceInfoProvider;
import com.netflix.discovery.DefaultEurekaClientConfig;
import com.netflix.discovery.DiscoveryClient;
import com.netflix.discovery.Jersey3DiscoveryClientOptionalArgs;
import com.netflix.discovery.converters.EurekaJacksonCodec;
import com.netflix.discovery.shared.transport.jersey3.Jersey3TransportClientFactories;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration(proxyBeanMethods = false)
@Profile("eureka")
public class EurekaRegistration {

    @Bean(destroyMethod = "shutdown")
    public DiscoveryClient eurekaClient(@Value("${EUREKA_SERVER_URL}") String serverUrl) {
        var instanceConfig = new MyDataCenterInstanceConfig() {
            @Override
            public String getHostName(boolean refresh) {
                return getIpAddress();
            }
        };
        var instanceInfo = new EurekaConfigBasedInstanceInfoProvider(instanceConfig).get();
        var applicationInfoManager = new ApplicationInfoManager(instanceConfig, instanceInfo);
        var clientConfig = new DefaultEurekaClientConfig() {
            @Override
            public List<String> getEurekaServerServiceUrls(String zone) {
                return List.of(serverUrl);
            }
        };
        var options = new Jersey3DiscoveryClientOptionalArgs();
        options.setAdditionalFilters(List.of(request -> {
            if (request.getEntity() instanceof InstanceInfo instance) {
                request.setEntity(EurekaJacksonCodec.getInstance().writeToString(instance));
            }
        }));
        var client = new DiscoveryClient(applicationInfoManager, clientConfig,
                new Jersey3TransportClientFactories(), options);
        applicationInfoManager.setInstanceStatus(InstanceStatus.UP);
        return client;
    }
}
