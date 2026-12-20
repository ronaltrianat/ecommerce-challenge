# ADR-0012: Sin Lombok ni MapStruct

* Estado: Aceptada
* Fecha: 2026-12-20

## Contexto
Reducir código repetitivo es deseable, pero ambas herramientas añaden procesamiento de anotaciones, magia de depuración y fricción con versiones nuevas de JDK.

## Decisión
Records para DTOs y comandos; entidades JPA con accesores explícitos; mapeadores escritos a mano en cada módulo.

## Consecuencias
* (+) Cero dependencias de generación de código; el compilador y el IDE ven todo.
* (−) Algo más de texto en entidades; compensado por que los records eliminan la mayor parte del código repetitivo.
