package com.salvador.bmxbuilder;

import com.salvador.bmxbuilder.cli.CliOptions;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BackendApplication {

    /**
     * With no CLI options this starts the web GUI as before. With CLI options (see CliOptions.USAGE)
     * it runs the agent from the terminal instead, e.g. java -jar bmx-agent.jar -input task.txt.
     */
    public static void main(String[] args) {
        CliOptions cli = CliOptions.parse(args);
        if (cli == null) {
            SpringApplication.run(BackendApplication.class, args);
            return;
        }
        if (cli.help()) {
            System.out.println(CliOptions.USAGE);
            return;
        }
        if (cli.error() != null) {
            System.err.println("Error: " + cli.error());
            System.err.println();
            System.err.println(CliOptions.USAGE);
            System.exit(2);
        }
        // command-line values win over .env and application.properties
        if (cli.apiKey() != null) {
            System.setProperty("groq.api-key", cli.apiKey());
        }
        if (cli.model() != null) {
            System.setProperty("groq.model", cli.model());
        }
        SpringApplication app = new SpringApplication(BackendApplication.class);
        app.setAdditionalProfiles("cli");   // no web server, quiet logs, BmxCli runs
        System.exit(SpringApplication.exit(app.run(args)));
    }

}
