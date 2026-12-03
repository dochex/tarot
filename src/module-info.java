module tarot {
	requires javafx.controls;
	requires javafx.graphics;
	
	opens tarot to javafx.graphics, javafx.fxml;
}
