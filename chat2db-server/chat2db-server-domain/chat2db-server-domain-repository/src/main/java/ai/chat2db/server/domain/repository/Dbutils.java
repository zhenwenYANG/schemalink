package ai.chat2db.server.domain.repository;

import ai.chat2db.server.tools.common.model.ConfigJson;
import ai.chat2db.server.tools.common.util.ConfigUtils;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.incrementer.DefaultIdentifierGenerator;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.logging.slf4j.Slf4jImpl;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.flywaydb.core.Flyway;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.yaml.snakeyaml.Yaml;

@Slf4j
public class Dbutils {

    private static final ThreadLocal<SqlSession> SQL_SESSION_THREAD_LOCAL = new ThreadLocal<>();

    public static void init() {
    }

    public static void setSession() {
        SqlSession session = sqlSessionFactory.openSession(true);
        SQL_SESSION_THREAD_LOCAL.set(session);
    }

    public static void removeSession() {
        SqlSession session = SQL_SESSION_THREAD_LOCAL.get();
        if (session != null) {
            session.close();
        }
        SQL_SESSION_THREAD_LOCAL.remove();
    }

    private static SqlSessionFactory sqlSessionFactory;

    static {
        try {
            before();
        } catch (IOException e) {
            log.error("Dbutils error", e);
        }
    }


    private static void before() throws IOException {
        SqlSessionFactoryBuilder builder = new SqlSessionFactoryBuilder();
        //This is the configuration object of mybatis-plus, which enhances the configuration of mybatis.
        MybatisConfiguration configuration = new MybatisConfiguration();
        //This is the initial configuration, this part of the code will be added later
        initConfiguration(configuration);
        //This is the initialization connector, such as the paging plug-in of mybatis-plus
        configuration.addInterceptor(initInterceptor());
        //Configuration log implementation
        configuration.setLogImpl(Slf4jImpl.class);
        //Scan the package where the mapper interface is located
        configuration.addMappers("ai.chat2db.server.domain.repository.mapper");
        //Globalconfig required to build mybatis-plus
        GlobalConfig globalConfig = GlobalConfigUtils.getGlobalConfig(configuration);
        //This parameter will automatically generate the basic method mapping that implements baseMapper.
        globalConfig.setSqlInjector(new DefaultSqlInjector());
        //Set up id generator
        globalConfig.setIdentifierGenerator(new DefaultIdentifierGenerator());
        //Set super class mapper
        globalConfig.setSuperMapperClass(BaseMapper.class);
        DataSource dataSource = initDataSource();
        Environment environment = new Environment("1", new JdbcTransactionFactory(), dataSource);
        configuration.setEnvironment(environment);
        //Set data source
        registryMapperXml(configuration, "mapper");
        //Build sqlSessionFactory
        sqlSessionFactory = builder.build(configuration);

        initFlyway(dataSource);
        //create session

    }

    private static void initFlyway(DataSource dataSource) {
        String currentVersion = ConfigUtils.getLocalVersion();
        ConfigJson configJson = ConfigUtils.getConfig();
        // Represents that the current version has been successfully launched
        if (StringUtils.isNotBlank(currentVersion) && configJson != null && StringUtils.equals(currentVersion,
                configJson.getLatestStartupSuccessVersion())) {
            return;
        }else {
            Flyway flyway = Flyway.configure()
                    .dataSource(dataSource)
                    .locations("classpath:db/migration")
                    .baselineOnMigrate(true)
                    .baselineVersion("0")
                    .load();
            flyway.migrate();


            configJson.setLatestStartupSuccessVersion(currentVersion);
            ConfigUtils.setConfig(configJson);
        }
    }

    /**
     * Initial configuration
     *
     * @param configuration
     */
    private static void initConfiguration(MybatisConfiguration configuration) {
        //Turn on camel case conversion
        configuration.setMapUnderscoreToCamelCase(true);
        //Configure adding data to automatically return the data primary key
        configuration.setUseGeneratedKeys(true);
    }

    /**
     * Initialize data source
     *
     * @return
     */
    private static DataSource initDataSource() {
        HikariDataSource dataSource = new HikariDataSource();
        // Use MySQL as internal metadata storage
        // Prefer DB_URL (or spring.datasource.url), fallback to host/port/dbName pieces from system env/props,
        // and finally parse application-{profile}.yml if available
        Map<String, String> yamlDs = loadDatasourceFromYaml();
        String dbUrl = firstNonBlank(
                System.getProperty("DB_URL"),
                System.getenv("DB_URL"),
                System.getProperty("spring.datasource.url"),
                System.getenv("SPRING_DATASOURCE_URL"),
                yamlDs.get("url")
        );
        String host = firstNonBlank(System.getProperty("DB_HOST"), System.getenv("DB_HOST"), "localhost");
        String port = firstNonBlank(System.getProperty("DB_PORT"), System.getenv("DB_PORT"), "13306");
        String dbName = firstNonBlank(System.getProperty("DB_NAME"), System.getenv("DB_NAME"), "xiaozhi");
        String user = firstNonBlank(
                System.getProperty("DB_USER"),
                System.getenv("DB_USER"),
                System.getProperty("spring.datasource.username"),
                System.getenv("SPRING_DATASOURCE_USERNAME"),
                yamlDs.get("username"),
                "root"
        );
        String password = firstNonBlank(
                System.getProperty("DB_PASSWORD"),
                System.getenv("DB_PASSWORD"),
                System.getProperty("spring.datasource.password"),
                System.getenv("SPRING_DATASOURCE_PASSWORD"),
                yamlDs.get("password"),
                ""
        );
        if (password == null) { // ensure driver always receives a value
            password = "";
        }

        String jdbcUrl = StringUtils.isNotBlank(dbUrl) ? dbUrl :
            "jdbc:mysql://" + host + ":" + port + "/" + dbName +
                "?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8&allowPublicKeyRetrieval=true";
        dataSource.setJdbcUrl(jdbcUrl);
        log.info("Internal metadata JDBC URL: {}", jdbcUrl);
        dataSource.setUsername(user);
        dataSource.setPassword(password);
        dataSource.setDriverClassName(firstNonBlank(
            System.getProperty("spring.datasource.driver-class-name"),
            System.getenv("SPRING_DATASOURCE_DRIVER_CLASS_NAME"),
            yamlDs.get("driver-class-name"),
            "com.mysql.cj.jdbc.Driver")
        );
        dataSource.setIdleTimeout(60000);
        dataSource.setAutoCommit(true);
        dataSource.setMaximumPoolSize(500);
        dataSource.setMinimumIdle(1);
        dataSource.setMaxLifetime(60000 * 10);
        dataSource.setConnectionTestQuery("SELECT 1");
        return dataSource;

    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String v : values) {
            if (StringUtils.isNotBlank(v)) {
                return v;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> loadDatasourceFromYaml() {
        Map<String, String> result = new LinkedHashMap<>();
        try {
            String active = firstNonBlank(System.getProperty("spring.profiles.active"), System.getenv("SPRING_PROFILES_ACTIVE"), "release");
            String[] candidates = new String[] {
                "application-" + active + ".yml",
                "application.yml"
            };
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            for (String name : candidates) {
                try (InputStream in = cl.getResourceAsStream(name)) {
                    if (in == null) {
                        continue;
                    }
                    Yaml yaml = new Yaml();
                    Object node = yaml.load(in);
                    if (!(node instanceof Map)) {
                        continue;
                    }
                    Map<String, Object> root = (Map<String, Object>) node;
                    Object spring = root.get("spring");
                    if (spring instanceof Map) {
                        Object ds = ((Map<String, Object>) spring).get("datasource");
                        if (ds instanceof Map) {
                            Map<String, Object> dsm = (Map<String, Object>) ds;
                            putIfPresent(result, "url", dsm.get("url"));
                            putIfPresent(result, "username", dsm.get("username"));
                            putIfPresent(result, "password", dsm.get("password"));
                            putIfPresent(result, "driver-class-name", dsm.get("driver-class-name"));
                            return result;
                        }
                    }
                }
            }
        } catch (Throwable ignore) {
        }
        return result;
    }

    private static void putIfPresent(Map<String, String> map, String key, Object val) {
        if (val != null) {
            String s = String.valueOf(val);
            map.put(key, s);
        }
    }

    /**
     * Initialize interceptor
     *
     * @return
     */
    private static Interceptor initInterceptor() {
        //Create mybatis-plus plug-in object
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        //Build a pagination plugin
        PaginationInnerInterceptor paginationInnerInterceptor = new PaginationInnerInterceptor();
        paginationInnerInterceptor.setDbType(DbType.MYSQL);
        paginationInnerInterceptor.setOverflow(true);
        paginationInnerInterceptor.setMaxLimit(2000L);
        interceptor.addInnerInterceptor(paginationInnerInterceptor);
        return interceptor;
    }

    /**
     * Parse mapper.xml file
     *
     * @param configuration
     * @param classPath
     * @throws IOException
     */
    private static void registryMapperXml(MybatisConfiguration configuration, String classPath) throws IOException {
        ClassLoader contextClassLoader = Thread.currentThread().getContextClassLoader();
        Enumeration<URL> mapper = contextClassLoader.getResources(classPath);
        while (mapper.hasMoreElements()) {
            URL url = mapper.nextElement();
            if (url.getProtocol().equals("file")) {
                String path = url.getPath();
                File file = new File(path);
                File[] files = file.listFiles();
                for (File f : files) {
                    FileInputStream in = new FileInputStream(f);
                    XMLMapperBuilder xmlMapperBuilder = new XMLMapperBuilder(in, configuration, f.getPath(), configuration.getSqlFragments());
                    xmlMapperBuilder.parse();
                    in.close();
                }
            } else {
                JarURLConnection urlConnection = (JarURLConnection) url.openConnection();
                JarFile jarFile = urlConnection.getJarFile();
                Enumeration<JarEntry> entries = jarFile.entries();
                while (entries.hasMoreElements()) {
                    JarEntry jarEntry = entries.nextElement();
                    if (jarEntry.getName().endsWith("Mapper.xml")) {
                        InputStream in = jarFile.getInputStream(jarEntry);
                        XMLMapperBuilder xmlMapperBuilder = new XMLMapperBuilder(in, configuration, jarEntry.getName(), configuration.getSqlFragments());
                        xmlMapperBuilder.parse();
                        in.close();
                    }
                }
            }
        }
    }

    public static <T> T getMapper(Class<T> clazz) {
        SqlSession session = SQL_SESSION_THREAD_LOCAL.get();
        return session.getMapper(clazz);
    }

//    public static void main(String[] args) {
//
//        ExecutorService e = Executors.newCachedThreadPool();
//        for (int i = 0; i < 20; i++) {
//            e.execute(() -> {
//                SqlSession session = sqlSessionFactory.openSession();
//                DataSourceMapper mapper = session.getMapper(DataSourceMapper.class);
//                DataSourceDO dataSourceDO = mapper.selectById(1);
//                session.close();
//                System.out.println(JSON.toJSONString(dataSourceDO));
//            });
//        }
//
//    }
}
