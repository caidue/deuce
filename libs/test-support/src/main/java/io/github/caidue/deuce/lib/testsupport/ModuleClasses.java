package io.github.caidue.deuce.lib.testsupport;

import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.junit.LocationProvider;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Imports exactly the main classes of the module under test ({@code target/classes}), whatever their package.
 *
 * <p>Importing by location instead of by package is what lets {@link BoundaryRules} catch a class that was
 * copied into a service under another service's package. Maven Surefire runs tests in the module directory.
 */
public final class ModuleClasses implements LocationProvider {

    @Override
    public Set<Location> get(Class<?> testClass) {
        Path classes = Path.of("target", "classes").toAbsolutePath();
        if (!Files.isDirectory(classes)) {
            throw new IllegalStateException("No compiled classes at " + classes + ". Run the tests from the module directory.");
        }
        return Set.of(Location.of(classes));
    }
}
