# Developer developer developer 

This section may lack crucial details. Don't hesitate to reach out on the [forum](https://github.com/javelit/javelit/discussions)!

## Common operations
*In commands below, `clean` is optional*.

**Compile**:
```
./mvnw clean compile
```

**Test**:
```
./mvnw clean test
```

**Build the jars**:
```
./mvnw clean install -DskipTests
```

**Build the doc**:
```bash
./mvnw clean package -Prelease -DskipTests
```

**Check new dependencies**:
```bash
./mvnw versions:display-dependency-updates
```


## Release a new version
1. Change the version in `pom.xml`, `README.md`, and in the `//DEPS` lines of `examples` and `snippetFiles`.
2. Merge the change in `main`, and wait for the tests to pass.
3. On GitHub, open *Actions* > *Publish to Maven Central* > *Run workflow*. It builds `main`, signs the files, and uploads them.
   Nothing is public yet.
4. Open https://central.sonatype.com/publishing/deployments, check the files, and click *Publish*. They are public after some minutes.
   A published version can never be changed or deleted: a fix needs a new version.
5. Create a GitHub release on the same commit. Its tag must be exactly the version in `pom.xml`, for example `1.0.2` and not `v1.0.2`.
   Never move the tag.

The workflow needs these secrets in the settings of the repository:

| Secret | What it is |
|---|---|
| `CENTRAL_USERNAME`, `CENTRAL_PASSWORD` | the user token from https://central.sonatype.com/usertoken |
| `MAVEN_GPG_PRIVATE_KEY` | the private key that signs the files: `gpg --armor --export-secret-keys` |
| `MAVEN_GPG_PASSPHRASE` | the passphrase of this key |

## Working on examples:
- Make sure you have the Jbang plugin installed in your IDE
- Mark the examples directory as sources to get IDE completion and highlighting
  - In IntelliJ IDE
    1. Right-click on the examples folder
    2. Mark directory as --> Sources Root
- Open an example. Jbang should be detected. 
  1. Open an example
  2. Right click anywhere in the file --> Sync JBang DEPS to Module

## Working on doc examples
The [Jt.java](src/main/java/io/javelit/core/Jt.java) class javadoc uses code snippets.
The snippets should be written in the [snippetFiles](snippetFiles) folder.
Examples should be deployed in railway, in the _docs_ project.
```bash
railway link -p docs
```

To deploy a new app:
Make sure the app in the [snippetFiles](snippetFiles) folder is pushed on GitHub.
Deploy on Railway:
```bash
# change this value with the correct one
APP_NAME=TextExample.java
railway deploy -t javelit-app -v "APP_URL=https://github.com/javelit/javelit/blob/main/snippetFiles/${APP_NAME}"
```

**Make sure to set the service as serverless in the UI afterwards**, then update the URL in the javadoc.

_NOTE: for the moment it is a mix of manual and CLI operations because the railway CLI does not support all the necessary operations_

The javadoc should then be written:
```javadoc
/**
* Write text without Markdown or HTML parsing.
* For monospace text, use {@link Jt#code}
* Examples:
* {@snippet file="TextExample.java" appUrl="<RAILWAY URL>" appHeight="300"}
*
* @param body The string to display.
*/
```

the recommended minimum appHeight is 250. (it is not enforced though) 

#### Resources
List snippets that don't have their link set yet
```bash
FILES=$(grep -Eo '\{@snippet file="[^"]+\.java" appUrl="TODO"' "src/main/java/io/javelit/core/Jt.java" | sed 's/{@snippet file="\([^"]*\)".*/\1/')
```

Deploy a list of names:
```bash
for APP_NAME in $FILES; do   railway deploy -t javelit-app     -v "APP_URL=https://github.com/javelit/javelit/blob/main/snippetFiles/${APP_NAME}";    sleep 3; done
```
