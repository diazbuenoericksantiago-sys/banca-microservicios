package com.banca.cliente.application.model;

/** Roles de la API. */
public enum Rol {
    /** Operador del banco: gestiona clientes, cuentas y movimientos. */
    ADMIN,
    /** Cliente: consulta y opera solo sus propios recursos. */
    CLIENTE
}
