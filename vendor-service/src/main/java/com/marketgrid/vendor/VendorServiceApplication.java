package com.marketgrid.vendor;
import org.springframework.boot.SpringApplication;import org.springframework.boot.autoconfigure.SpringBootApplication;import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
@SpringBootApplication @EnableDiscoveryClient public class VendorServiceApplication{public static void main(String[]a){SpringApplication.run(VendorServiceApplication.class,a);}}
