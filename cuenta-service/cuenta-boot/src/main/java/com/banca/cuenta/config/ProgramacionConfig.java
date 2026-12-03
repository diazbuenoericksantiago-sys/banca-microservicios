package com.banca.cuenta.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa las tareas programadas: limpieza de claves de idempotencia y eventos ya procesados. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class ProgramacionConfig {}
