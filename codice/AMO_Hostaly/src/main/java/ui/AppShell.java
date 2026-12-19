package ui;

import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.theme.Theme;
import com.vaadin.flow.theme.lumo.Lumo;

/**
 * Application shell: Lumo is the only theme used by the Java views
 * (SRS UI-01).
 */
@Theme(themeClass = Lumo.class)
public class AppShell implements AppShellConfigurator {
}
