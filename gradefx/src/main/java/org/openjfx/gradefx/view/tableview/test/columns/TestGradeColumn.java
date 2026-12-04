package org.openjfx.gradefx.view.tableview.test.columns;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.openjfx.gradefx.model.Grade;
import org.openjfx.gradefx.model.GradeSystem;
import org.openjfx.gradefx.model.Group;
import org.openjfx.gradefx.model.Student;
import org.openjfx.gradefx.model.Test;
import org.openjfx.kafx.controller.TranslationController;
import org.openjfx.kafx.converter.BigDecimalConverter;
import org.openjfx.kafx.view.tableview.TableCellEditComparator;
import org.openjfx.kafx.view.tableview.TableColumnFooter;

import javafx.beans.binding.Bindings;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.util.Subscription;

public class TestGradeColumn extends TableColumnFooter<Student, Grade> {

	private final Test test;
	private final BigDecimalConverter gradeAvgConverter = new BigDecimalConverter();

	public TestGradeColumn(Group group, Test test) {
		super(TranslationController.translate("test_grade"));
		this.test = test;

		this.setCellValueFactory(data -> test.gradeProperty(data.getValue()));
		GradeSystem gradeSystem = group.getGradeSystem();
		this.setCellFactory(_ -> new TableCellEditComparator<>(gradeSystem.getGradeComparator(), gradeSystem.getWorst(),
				gradeSystem.getBest(), gradeSystem.getGradeConverter(), Pos.CENTER, true) {
			private Subscription rowChanges = Subscription.EMPTY;
			private Subscription fixedChanges = Subscription.EMPTY;

			{
				tableRowProperty().subscribe(row -> {
					rowChanges.unsubscribe();
					fixedChanges.unsubscribe();
					rowChanges = Subscription.EMPTY;
					fixedChanges = Subscription.EMPTY;
					pseudoClassStateChanged(PseudoClass.getPseudoClass("fixed-value"), false);
					editableProperty().unbind();
					if (row != null) {
						editableProperty().bind(
								Bindings.createBooleanBinding(() -> test.studentsProperty().contains(row.getItem()),
										test.studentsProperty(), row.itemProperty()));
						// TODO make this visible for overview table?
						
						rowChanges = row.itemProperty().subscribe(student -> {
							fixedChanges.unsubscribe();
							fixedChanges = Subscription.EMPTY;

							if (student == null) {
								pseudoClassStateChanged(PseudoClass.getPseudoClass("fixed-value"), false);
							} else {
								fixedChanges = test.gradeFixedProperty(student).subscribe(
										fixed -> pseudoClassStateChanged(PseudoClass.getPseudoClass("fixed-value"),
												fixed));
							}
						});
					} else {
						setEditable(false);
					}
				});
			}
		});
		this.setComparator(gradeSystem.getGradeComparator());

		this.gradeAvgConverter.getDecimalFormat().setRoundingMode(RoundingMode.HALF_UP);
		this.gradeAvgConverter.getDecimalFormat().setMinimumFractionDigits(2);
		this.gradeAvgConverter.getDecimalFormat().setMaximumFractionDigits(2);
		this.gradeAvgConverter.getDecimalFormat().setRoundingMode(RoundingMode.DOWN);
		this.footerText().bind(Bindings.createStringBinding(() -> {
			BigDecimal avg = test.getAvgGrade();
			if (avg == null) {
				return "-";
			} else {
				return this.gradeAvgConverter.toString(avg);
			}
		}, test.avgGradeProperty()));

		this.setSortable(true);
		this.setReorderable(false);
		this.setOnEditCommit(e -> {
			if (!test.studentsProperty().contains(e.getRowValue())) {
				test.addStudent(e.getRowValue());
			}
			if (e.getNewValue() != e.getOldValue() && (e.getNewValue() == null && e.getOldValue() != null
					|| e.getNewValue() != null && e.getOldValue() == null
					|| gradeSystem.getGradeComparator().compare(e.getNewValue(), e.getOldValue()) != 0)) {
				if (test.getUsePoints()) {
					test.setGradeFixed(e.getRowValue(), true);
				}
				test.setGrade(e.getRowValue(), e.getNewValue());
			}
		});
	}

	public Test getTest() {
		return this.test;
	}

}
