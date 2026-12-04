package org.openjfx.gradefx.view.tableview.test.columns;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.function.Function;

import org.openjfx.gradefx.model.Student;
import org.openjfx.gradefx.model.Test.TestTask;
import org.openjfx.gradefx.model.Test.TestTask.TestTaskPointsDecoration;
import org.openjfx.kafx.controller.TranslationController;
import org.openjfx.kafx.converter.BigDecimalConverter;
import org.openjfx.kafx.view.control.ComparableField;
import org.openjfx.kafx.view.style.Styles;
import org.openjfx.kafx.view.tableview.TableCellEditComparable;
import org.openjfx.kafx.view.tableview.TableColumnFooter;

import javafx.beans.binding.Bindings;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.paint.Color;
import javafx.util.Subscription;

public class TestTaskColumn extends TableColumnFooter<Student, BigDecimal> {

	private final Label name = new Label();
	private final Label points = new Label();
	private final TestTask testTask;

	private final ChangeListener<Boolean> leafChanges;

	public TestTaskColumn(TestTask testTask, Function<TestTask, TestTaskColumn> createTestTaskColumn) {
		this.testTask = testTask;
		this.setReorderable(false);
		BigDecimalConverter bigDecimalConverter = new BigDecimalConverter();

		this.name.textProperty().bind(testTask.nameProperty());
		this.name.setStyle("-fx-text-fill: -fx-text-base-color;");
		this.points.textProperty().bind(testTask.maxPointsProperty().map(
				v -> bigDecimalConverter.toString(v) + " " + TranslationController.translate("test_points_short")));
		this.points.setStyle("-fx-text-fill: -fx-text-base-color; -fx-font-style: italic; -fx-font-weight: normal;");
		BorderPane graphic = new BorderPane();
		BorderPane.setAlignment(this.name, Pos.CENTER);
		BorderPane.setAlignment(this.points, Pos.CENTER);
		graphic.setCenter(this.name);
		this.setGraphic(graphic);
		this.setCellValueFactory(data -> testTask.pointsProperty(data.getValue()));
		this.setCellFactory(
				_ -> new TableCellEditComparable<>(BigDecimal.ZERO, null, bigDecimalConverter, Pos.CENTER, true) {
					private Subscription maxPointsChanges = Subscription.EMPTY;
					private Subscription rowChanges = Subscription.EMPTY;
					private Subscription colorChanges = Subscription.EMPTY;

					{
						itemProperty().subscribe(_ -> updatePointsStyle());
						tableViewProperty().subscribe(table -> {
							maxPointsChanges.unsubscribe();
							maxPointsChanges = table == null ? Subscription.EMPTY
									: testTask.maxPointsProperty().subscribe(_ -> updatePointsStyle());
						});

						Label label = new Label();
						graphic = label;

						ColorPicker picker = new ColorPicker();
						// FIXME without this, custom colors hyperlink crashes
						picker.getStyleClass().add("color-picker-no-custom");

						ContextMenu menu = new ContextMenu(new CustomMenuItem(picker));
						menu.setOnShown(_ -> {
							picker.setTranslateY(-menu.getHeight());
							picker.setTranslateX(-10);
							picker.show();
						});

						picker.setOnAction(_ -> {
							var row = getTableRow();
							if (row != null && row.getItem() != null) {
								testTask.setDecorationColor(row.getItem(), picker.getValue());
							}
						});

						tableRowProperty().subscribe(row -> {
							rowChanges.unsubscribe();
							if (row == null) {
								rowChanges = Subscription.EMPTY;
								showStudent(null, label, picker, menu);
							} else {
								rowChanges = row.itemProperty()
										.subscribe(student -> showStudent(student, label, picker, menu));
							}
						});
					}

					private void updatePointsStyle() {
						BigDecimal value = getItem();
						BigDecimal maximum = testTask.getMaxPoints();
						pseudoClassStateChanged(PseudoClass.getPseudoClass("fixed-value"),
								value != null && maximum != null && value.compareTo(maximum) > 0);
					}

					private void showStudent(Student student, Label label, ColorPicker picker, ContextMenu menu) {
						colorChanges.unsubscribe();
						label.textProperty().unbind();

						if (student == null) {
							colorChanges = Subscription.EMPTY;
							setContextMenu(null);
							label.setText("");
							label.setStyle("-fx-text-fill: red;");
							picker.setValue(Color.RED);
							return;
						}

						setContextMenu(menu);
						label.textProperty().bind(testTask.pointsDecorationProperty(student).asString());
						colorChanges = testTask.decorationColorProperty(student).subscribe(color -> {
							label.setStyle("-fx-text-fill: " + Styles.toHexString(color) + ";");
							picker.setValue(color);
						});
					}

					@Override
					protected ComparableField<BigDecimal> createControl() {
						ComparableField<BigDecimal> field = super.createControl();
						// this allows changing the tendency marking even when typing the points
						// although it isn't visible in that stage
						// works only since the keys used are not typed anyway
						field.setOnKeyPressed(event -> {
							if (event.getCode() == KeyCode.PLUS || event.getCode() == KeyCode.ADD) {
								Student student = this.getTableRow().getItem();
								if (testTask.getPointsDecoration(student) == TestTaskPointsDecoration.UP) {
									testTask.setPointsDecoration(student, TestTaskPointsDecoration.NONE);
								} else {
									testTask.setPointsDecoration(student, TestTaskPointsDecoration.UP);
								}
								event.consume();
							} else if (event.getCode() == KeyCode.MINUS || event.getCode() == KeyCode.SUBTRACT) {
								Student student = this.getTableRow().getItem();
								if (testTask.getPointsDecoration(student) == TestTaskPointsDecoration.DOWN) {
									testTask.setPointsDecoration(student, TestTaskPointsDecoration.NONE);
								} else {
									testTask.setPointsDecoration(student, TestTaskPointsDecoration.DOWN);
								}
								event.consume();
							}
						});
						return field;
					}

				});
		leafChanges = (_, _, isLeaf) -> {
			if (isLeaf) {
				graphic.setBottom(this.points);
				getColumns().clear();
			} else {
				graphic.setBottom(null);
			}
		};

		testTask.leafProperty().addListener(new WeakChangeListener<>(leafChanges));
		leafChanges.changed(testTask.leafProperty(), null, testTask.isLeaf());
		
		if (!testTask.isLeaf()) {
			for (TreeItem<TestTask> t : testTask.getChildren()) {
				getColumns().add(createTestTaskColumn.apply((TestTask) t));
			}
		}
		// footer
		BigDecimalConverter avgConverter = new BigDecimalConverter();
		avgConverter.getDecimalFormat().setMinimumFractionDigits(1);
		avgConverter.getDecimalFormat().setMaximumFractionDigits(1);
		this.footerText().bind(Bindings.createStringBinding(() -> {
			BigDecimal avg = testTask.getAvgPoints();
			if (avg == null) {
				return "-";
			} else {
				return avgConverter.toString(avg.setScale(1, RoundingMode.HALF_UP));
			}
		}, testTask.avgPointsProperty()));
	}

	public double getWidthSum(Function<Double, Double> snapSizeX) {
		if (!this.getColumns().isEmpty()) {
			double width = 0;
			for (TableColumn<Student, ?> c : this.getColumns()) {
				if (c instanceof TestTaskColumn) {
					width += ((TestTaskColumn) c).getWidthSum(snapSizeX);
				} else {
					width += snapSizeX.apply(c.getWidth());
				}
			}
			return width;
		} else {
			return snapSizeX.apply(getWidth());
		}
	}

	public TestTask getTestTask() {
		return this.testTask;
	}

}