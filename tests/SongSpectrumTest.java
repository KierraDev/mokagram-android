import org.telegram.messenger.mokagram.SongSpectrum;

public class SongSpectrumTest {
    public static void main(String[] args) {
        int[] bins = {1, 3, 5, 10, 20, 40, 80, 150, 300};
        float[] bands = new float[SongSpectrum.BANDS];
        for (int i = 0; i <= bins.length; i++) {
            byte[] data = new byte[1024];
            data[0] = 127;
            data[1] = -128;
            if (i < bins.length) data[2 * bins[i] + 1] = -48;
            SongSpectrum.read(data, 48000000, bands);
            for (int n = 0; n < bands.length; n++) {
                if ((bands[n] > 0) != (n == i) || bands[n] > 1) throw new AssertionError(i + "/" + n);
            }
        }
        SongSpectrum.listen(true);
        for (int i=0;i<bins.length;i++) {
            float[] real = new float[1024];
            real[bins[i]]=20;
            long time=10000+500*i;
            SongSpectrum.publish(real,new float[1024],48000,time);
            if (SongSpectrum.sample(time,bands)) throw new AssertionError("early");
            if (!SongSpectrum.sample(time+120,bands)) throw new AssertionError("missing");
            for (int n=0;n<bands.length;n++) {
                if ((bands[n]>0)!=(n==i) || bands[n]>1) throw new AssertionError("pcm "+i+"/"+n);
            }
            if (SongSpectrum.sample(time+310,bands)) throw new AssertionError("stale");
        }
        org.telegram.messenger.FourierTransform.FFT fft =
                new org.telegram.messenger.FourierTransform.FFT(1024,48000);
        for (int i=0;i<bins.length;i++) {
            float[] data = new float[1024];
            for (int k=0;k<data.length;k++) data[k] = (float)(.1*Math.sin(2*Math.PI*k*bins[i]/data.length));
            fft.forward(data);
            long now=20000+500*i;
            SongSpectrum.publish(fft.getSpectrumReal(),fft.getSpectrumImaginary(),48000,now);
            if (!SongSpectrum.sample(now+120,bands) || bands[i]<.5f) throw new AssertionError("fft "+i);
            for (int b=0;b<bands.length;b++) if (i!=b && bands[b]>.05f) throw new AssertionError("spill "+b);
        }
        SongSpectrum.listen(false);
        if (SongSpectrum.wanted() || SongSpectrum.sample(24120,bands)) throw new AssertionError("leak");
        System.out.println("SongSpectrumTest passed");
    }
}
