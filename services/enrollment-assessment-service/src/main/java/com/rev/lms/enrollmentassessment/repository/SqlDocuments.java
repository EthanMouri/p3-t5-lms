package com.rev.lms.enrollmentassessment.repository;

import java.sql.*;
import java.time.*;
import java.util.*;
import org.bson.Document;
import org.springframework.jdbc.core.JdbcTemplate;

/** Maps the service's existing relational/JSON columns to private assessment snapshots. */
final class SqlDocuments {
    private SqlDocuments(){}
    static List<Document> read(JdbcTemplate jdbc,String sql,Object... args){
        return jdbc.query(sql,(r,i)->{
            Document d=new Document();
            var meta=r.getMetaData();
            for(int c=1;c<=meta.getColumnCount();c++){
                String name=meta.getColumnLabel(c);
                Object value=r.getObject(c);
                if(Set.of("draft","published","draft_summary","published_summary","snapshot","answers").contains(name) && value!=null)
                    value=normalize(Document.parse(r.getString(c)));
                else if(meta.getColumnType(c)==Types.TIMESTAMP || meta.getColumnTypeName(c).equalsIgnoreCase("DATETIME")){
                    LocalDateTime dt=r.getObject(c,LocalDateTime.class);
                    value=dt==null?null:java.util.Date.from(dt.toInstant(ZoneOffset.UTC));
                } else if(Set.of("grade_synced","expired").contains(name)) value=r.getBoolean(c);
                else if(value instanceof Number n && !name.equals("version")&&!name.equals("answer_revision")) value=n.intValue();
                d.put(name,value);
            }
            return d;
        },args);
    }
    static Document first(List<Document> docs){return docs.isEmpty()?null:docs.getFirst();}
    private static Document normalize(Document d){
        d.replaceAll((k,v)->{
            if(v instanceof Document nested) return normalize(nested);
            if(v instanceof List<?> list) return list.stream().map(x->x instanceof Document nested?normalize(nested):x).toList();
            if(v instanceof String s && (k.endsWith("_at")||k.equals("due_by"))) {
                try{return java.util.Date.from(Instant.parse(s));}catch(DateTimeException ignored){}
            }
            return v;
        });
        return d;
    }
    static Object param(Object v){
        if(v instanceof java.util.Date d) return LocalDateTime.ofInstant(d.toInstant(),ZoneOffset.UTC);
        if(v instanceof Document d) return d.toJson();
        return v;
    }
    static void insert(JdbcTemplate jdbc,String table,Document d,String cols){
        String[] keys=cols.split(",");
        jdbc.update("INSERT INTO "+table+" ("+cols+") VALUES ("+String.join(",",Collections.nCopies(keys.length,"?"))+")",
            Arrays.stream(keys).map(k->param(d.get(k))).toArray());
    }
    static int replace(JdbcTemplate jdbc,String table,Document d,String cols,String where,Object... filters){
        String[] keys=cols.split(",");
        List<Object> args=new ArrayList<>(Arrays.stream(keys).map(k->param(d.get(k))).toList());
        args.addAll(Arrays.asList(filters));
        return jdbc.update("UPDATE "+table+" SET "+String.join(",",Arrays.stream(keys).map(k->k+"=?").toList())+" WHERE "+where,args.toArray());
    }
    static LocalDateTime utc(Instant now){return LocalDateTime.ofInstant(now,ZoneOffset.UTC);}
}
