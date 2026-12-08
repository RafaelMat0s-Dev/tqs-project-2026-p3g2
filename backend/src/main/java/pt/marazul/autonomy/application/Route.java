package pt.marazul.autonomy.application;

/** Percurso entre dois hubs: consumo em décimas de pp (14,1 pp = 141) e carga mínima inteira em %. */
public record Route(int consumptionTenthsPp, int requiredBatteryPercentage) {
}
