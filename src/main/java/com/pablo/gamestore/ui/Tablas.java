package com.pablo.gamestore.ui;

import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;

import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Configuración de columnas de TableView.
 *
 * La columna guarda el VALOR REAL (número, importe, fecha) y solo lo convierte a texto
 * al pintarlo. Así, al pulsar la cabecera, JavaFX ordena por el valor y no por el texto
 * (antes "123" quedaba entre "0" y "45" porque se comparaban cadenas).
 */
public final class Tablas {

    private Tablas() {
    }

    /** Columna ordenable por su valor, mostrada con el formato indicado. */
    public static <S, T extends Comparable<? super T>> void columna(TableColumn<S, T> col,
                                                                     Function<S, T> valor,
                                                                     Function<T, String> formato) {
        columna(col, valor, formato, v -> false, null);
    }

    /** Igual que la anterior, y además añade una clase CSS a las celdas que cumplan la condición. */
    public static <S, T extends Comparable<? super T>> void columna(TableColumn<S, T> col,
                                                                     Function<S, T> valor,
                                                                     Function<T, String> formato,
                                                                     Predicate<T> resaltar,
                                                                     String claseCss) {
        col.setCellValueFactory(c -> new SimpleObjectProperty<>(valor.apply(c.getValue())));
        col.setCellFactory(c -> new TableCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formato.apply(item));
                if (claseCss != null) {
                    getStyleClass().remove(claseCss);
                    if (!empty && item != null && resaltar.test(item)) {
                        getStyleClass().add(claseCss);
                    }
                }
            }
        });
    }

    /** Columna de texto (orden alfabético). */
    public static <S> void texto(TableColumn<S, String> col, Function<S, String> valor) {
        columna(col, valor, Function.identity());
    }
}
