package com.banca.cliente.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa las tareas programadas: relay del outbox y limpieza de eventos ya publicados. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class ProgramacionConfig {}
