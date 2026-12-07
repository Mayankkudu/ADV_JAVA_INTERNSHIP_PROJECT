package com.accessable.survey;
import java.net.URI; import java.net.http.*;
public final class SurveyClient { private SurveyClient(){} public static void main(String[] a) throws Exception { if(a.length==0){System.out.println("Usage: SurveyClient <http-url>");return;} var r=HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(a[0])).GET().build(),HttpResponse.BodyHandlers.ofString()); System.out.println(r.statusCode()+" "+r.body()); } }
