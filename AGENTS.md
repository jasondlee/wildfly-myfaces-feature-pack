# AGENTS.md

## Project Overview

This is a WildFly Galleon Feature-Pack that integrates Apache MyFaces 4.1 as an alternative Jakarta Faces implementation for WildFly. When provisioned, it configures MyFaces as the default JSF implementation, replacing the standard Mojarra implementation.

**Key Technologies:**
- JDK 25+ to build, with Java 17 bytecode
- Maven 3.6.2+ (project uses Maven wrapper `./mvnw`)
- WildFly 42.x / WildFly Core 34.x
- Galleon (WildFly's provisioning system)
- Apache MyFaces 4.1.x

## Module Architecture

The project is a multi-module Maven build with four main modules:

### myfaces-injection
Contains CDI injection support that bridges MyFaces to WildFly's dependency injection framework.

**Key Classes:**
- `MyFacesInjectionProvider`: Implements MyFaces SPI for WildFly-managed injection
- `MyFacesAnnotationProvider`: Provides annotation scanning integration
- `MyFacesContainerInitializer`: ServletContainerInitializer for bootstrapping

### galleon-content
Defines the Galleon packaging artifacts:
- **Layer spec** (`layers/standalone/myfaces/layer-spec.xml`): Defines the "myfaces" layer with dependencies on CDI and JSF layers
- **Module descriptors** (`modules/`): JBoss Modules XML files defining MyFaces API, implementation, and injection modules
- **License metadata**: Tracks dependency licenses for compliance

### myfaces-feature-pack
The main feature-pack assembly that combines galleon-content with WildFly's EE Galleon Pack. Uses `wildfly-galleon-maven-plugin` to build the final feature-pack ZIP.

### testsuite
Integration tests that provision WildFly with the MyFaces feature-pack and validate functionality.

**Test execution modes:**
- Standard WildFly server installation
- Bootable JAR (regular)
- Bootable JAR (preview)

All three modes are tested in parallel during `mvn test`.

## Build Commands

```bash
# Full build with tests
mvn clean install

# Skip tests
mvn clean install -DskipTests

# Run specific test
mvn test -Dtest=SubsystemSanityTestCase -pl testsuite/subsystem

# Build only feature-pack (skip testsuite)
mvn clean install -DskipTests -pl \!testsuite
```

## Galleon Layer Architecture

The feature-pack defines a single layer: `myfaces`

**Layer Dependencies:**
- `cdi` (from WildFly)
- `jsf` (from WildFly)

**Layer Effect:**
Sets `default-jsf-impl-slot=myfaces` on the JSF subsystem, switching from Mojarra to MyFaces.

**Packages Installed:**
- `jakarta.faces.api.myfaces` - MyFaces API module
- `jakarta.faces.impl.myfaces` - MyFaces implementation module
- `org.jboss.as.jsf-injection.myfaces` - WildFly injection bridge

## Release Process

Run the Maven Release Plugin from the repository root. The release profile in
`myfaces-feature-pack/pom.xml` runs JReleaser after the feature-pack ZIP is built.

```bash
# Standard release
./mvnw release:clean release:prepare release:perform \
    -DreleaseVersion=3.0.1.Final -DdevelopmentVersion=3.0.2-SNAPSHOT

# Rehearse the POM and SCM changes without committing, tagging, pushing, or deploying
./mvnw release:clean release:prepare release:perform \
    -DreleaseVersion=3.0.1.Final -DdevelopmentVersion=3.0.2-SNAPSHOT \
    -DdryRun=true -DpushChanges=false
```

Omit the version arguments to enter them interactively. The Git tag is derived
from the release version.

1. `release:prepare` runs `clean install`, commits the release POMs, creates a
   signed tag, and advances the POMs to the next snapshot. It pushes those
   changes by default.
2. `release:perform` checks out the tag and deploys with the `release` and
   `central-release` profiles. JBoss Parent signs and publishes Maven artifacts
   to Maven Central. JReleaser creates the GitHub release with a generated
   changelog and attaches the signed feature-pack ZIPs.

JReleaser marks releases with `Alpha`, `Beta`, `CR`, `RC`, `Milestone`, or
`Preview` qualifiers as prereleases. During a deploy, set
`-Djreleaser.dryrun=true` on the Maven Release Plugin to skip JReleaser's remote
operations. Use the Maven dry-run command above to skip deployment entirely.

| Requirement | Configuration |
|-------------|---------------|
| Maven Central credentials | `settings.xml` server with ID `central` |
| Git tag and Maven artifact signing | Local GPG signing key |
| GitHub release token | `JRELEASER_GITHUB_TOKEN` |
| JReleaser ZIP signing | `JRELEASER_GPG_PASSPHRASE`, `JRELEASER_GPG_PUBLIC_KEY`, `JRELEASER_GPG_SECRET_KEY` |

## Version Updates

When updating dependency versions:
- **WildFly version**: Update `version.org.wildfly` in root pom.xml
- **MyFaces version**: Update `version.org.apache.myfaces` in root pom.xml
- **Galleon plugins**: Update `version.org.wildfly.galleon-plugins` in root pom.xml

Module versions in `galleon-content/src/main/resources/modules/` use Maven filtering - they reference `${version.org.apache.myfaces}` which gets replaced during build.

## Testing Strategy

Tests provision a full WildFly server with the MyFaces feature-pack, then validate:
- Subsystem configuration is correct
- MyFaces modules are properly installed
- Layer provisioning works correctly

The test harness uses `wildfly-core-test-runner` to manage server lifecycle.

## Branch Strategy

- **master**: Main development branch for 3.x releases (Jakarta EE 11 and Faces 4.1)
- **2.0.x**: Maintenance branch for 2.x releases (Jakarta EE 10 and Faces 4.0)

Tags follow the format: `X.Y.Z.Final` (e.g., `3.0.0.Final`).
