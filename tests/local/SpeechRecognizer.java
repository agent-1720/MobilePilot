package android.speech;
public class SpeechRecognizer {
 public static String RESULTS_RECOGNITION="text";
 public static boolean available=true;
 public static RecognitionListener listener;
 public static boolean isOnDeviceRecognitionAvailable(Object v){return available;}
 public static SpeechRecognizer createOnDeviceSpeechRecognizer(Object v){return new SpeechRecognizer();}
 public void setRecognitionListener(RecognitionListener l){listener=l;}
 public void startListening(android.content.Intent i){}
 public void cancel(){} public void destroy(){}
}
