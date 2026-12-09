package ua.ztu.mapz.clonearmy.domain;

/** Інтерфейс обчислення та звіряння детермінованої контрольної суми (Лаб. 2). */
public interface Verifiable {
    String computeChecksum();

    boolean verifyChecksum(String expected);
}
