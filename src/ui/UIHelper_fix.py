content = open('UIHelper.java').read()
old = '''    private static void styleAlert(Alert a) {
        DialogPane dp = a.getDialogPane();
        dp.setStyle("-fx-background-color: #1e2035; -fx-border-color: #2a2d4a;");
        dp.lookup(".content.label") != null; // just accesses the pane
        if (dp.getScene() != null && dp.getScene().getWindow() != null) {
            // already shown
        }
    }'''
new = '''    private static void styleAlert(Alert a) {
        DialogPane dp = a.getDialogPane();
        dp.setStyle("-fx-background-color: #1e2035; -fx-border-color: #2a2d4a;");
    }'''
open('UIHelper.java', 'w').write(content.replace(old, new))
print("done")
