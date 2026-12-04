package org.openjfx.gradefx.view.tableview.test.columns;

import java.math.BigDecimal;

import org.openjfx.gradefx.model.Student;
import org.openjfx.gradefx.model.Test;
import org.openjfx.kafx.controller.TranslationController;
import org.openjfx.kafx.converter.BigDecimalConverter;
import org.openjfx.kafx.view.tableview.TableCellEditComparable;
import org.openjfx.kafx.view.tableview.TableColumnFooter;

import javafx.beans.binding.Bindings;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.util.Subscription;

public class TestSumColumn extends TableColumnFooter<Student, BigDecimal> {

	private final Label name = new Label();
	private final Label points = new Label();
	private final BigDecimalConverter avgConverter = new BigDecimalConverter();

	public TestSumColumn(Test test) {
		this.setCellValueFactory(data -> test.totalPointsProperty(data.getValue()));
		BigDecimalConverter bigDecimalConverter = new BigDecimalConverter();
		this.setCellFactory(
				_ -> new TableCellEditComparable<>(BigDecimal.ZERO, null, bigDecimalConverter, Pos.CENTER, true) {
					private Subscription rowChanges = Subscription.EMPTY;
					private Subscription fixedChanges = Subscription.EMPTY;

					{
					    tableRowProperty().subscribe(row -> {
					        rowChanges.unsubscribe();
					        fixedChanges.unsubscribe();
					        rowChanges = Subscription.EMPTY;
					        fixedChanges = Subscription.EMPTY;
					        pseudoClassStateChanged(PseudoClass.getPseudoClass("fixed-value"), false);

					        if (row != null) {
					            rowChanges = row.itemProperty().subscribe(student -> {
					                fixedChanges.unsubscribe();
					                fixedChanges = Subscription.EMPTY;

					                if (student == null) {
					                    pseudoClassStateChanged(
					                            PseudoClass.getPseudoClass("fixed-value"), false);
					                } else {
					                    fixedChanges = test.totalPointsFixedProperty(student).subscribe(
					                            fixed -> pseudoClassStateChanged(
					                                    PseudoClass.getPseudoClass("fixed-value"), fixed));
					                }
					            });
					        }
					    });
					}
				});
		this.name.setText("\u2211");
		this.name.setStyle("-fx-text-fill: -fx-text-base-color;");
		this.points.textProperty().bind(test.maxPointsProperty().map(
				v -> bigDecimalConverter.toString(v) + " " + TranslationController.translate("test_points_short")));
		this.points.setStyle("-fx-text-fill: -fx-text-base-color; -fx-font-style: italic; -fx-font-weight: normal;");
		BorderPane graphic = new BorderPane();
		BorderPane.setAlignment(this.name, Pos.CENTER);
		BorderPane.setAlignment(this.points, Pos.CENTER);
		graphic.setCenter(this.name);
		graphic.setBottom(this.points);
		this.setGraphic(graphic);

		this.avgConverter.getDecimalFormat().setMinimumFractionDigits(1);
		this.avgConverter.getDecimalFormat().setMaximumFractionDigits(1);
		this.footerText().bind(Bindings.createStringBinding(() -> {
			BigDecimal avg = test.getAvgPoints();
			if (avg == null) {
				return "-";
			} else {
				return this.avgConverter.toString(avg);
			}
		}, test.avgPointsProperty()));

		this.setSortable(true);
		this.setReorderable(false);
		this.setEditable(true);
		this.setOnEditCommit(e -> {
			if (e.getNewValue() == null && e.getOldValue() == null) {
				return;
			} else if (e.getNewValue() == null && e.getOldValue() != null
					|| e.getNewValue() != null && e.getOldValue() == null
					|| e.getNewValue().compareTo(e.getOldValue()) != 0) {
				if (test.getUseTasks()) {
					test.setTotalPointsFixed(e.getRowValue(), true);
				}
				test.setTotalPoints(e.getRowValue(), e.getNewValue());
			}
		});
		this.visibleProperty().bind(test.usePointsProperty());
	}

}
