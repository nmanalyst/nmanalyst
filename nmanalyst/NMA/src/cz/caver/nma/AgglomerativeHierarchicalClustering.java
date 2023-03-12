package cz.caver.nma;

/**
 *
 * @author pierrebedoucha
 */
public class AgglomerativeHierarchicalClustering {

    private final double[][] data;

    public AgglomerativeHierarchicalClustering(double[][] matArray) {
        this.data = matArray;
    }

    public void cluster() {
        int n = data.length;

        // Initialize cluster assignments
        int[] clusters = new int[n];
        for (int i = 0; i < n; i++) {
            clusters[i] = i;
        }

        // Initialize distances between clusters
        double[][] dist = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double d = calculateDistance(data[i], data[j]); // Implement this method to calculate distance between two rows of data
                dist[i][j] = d;
                dist[j][i] = d;
            }
        }

        // Perform agglomerative clustering
        while (n > 1) {
            // Find closest pair of clusters
            double minDist = Double.MAX_VALUE;
            int minI = -1, minJ = -1;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    if (dist[i][j] < minDist) {
                        minDist = dist[i][j];
                        minI = i;
                        minJ = j;
                    }
                }
            }

            // Merge closest pair of clusters
            for (int i = 0; i < n; i++) {
                if (clusters[i] == minJ) {
                    clusters[i] = minI;
                } else if (clusters[i] > minJ) {
                    clusters[i]--;
                }
            }

            // Update distances between clusters
            for (int i = 0; i < n; i++) {
                if (i == minI) {
                    continue;
                }
                dist[minI][i] = calculateDistance(data[minI], data[i]);
                dist[i][minI] = dist[minI][i];
            }

            // Remove merged cluster from distances
            for (int i = 0; i < minJ; i++) {
                dist[minJ][i] = dist[n - 1][i];
            }
            for (int i = minJ + 1; i < n; i++) {
                dist[i - 1][i] = dist[n - 1][i];
            }

            n--;
        }
    }

    public int[] getSortedIndices() {
        int numPoints = data.length;
        int[] sortedIndices = new int[numPoints];
        int[] clusterIndices = new int[numPoints];
        int numClusters = numPoints;
        for (int i = 0; i < numPoints; i++) {
            clusterIndices[i] = i;
        }

        double[] distances = new double[numPoints * (numPoints - 1) / 2];
        int index = 0;
        for (int i = 0; i < numPoints; i++) {
            for (int j = i + 1; j < numPoints; j++) {
                distances[index++] = calculateDistance(data[i], data[j]);
            }
        }

        for (int i = 0; i < numPoints - 1; i++) {
            int minIndex = -1;
            double minDist = Double.MAX_VALUE;
            for (int j = 0; j < numClusters; j++) {
                for (int k = j + 1; k < numClusters; k++) {
                    int c1 = clusterIndices[j];
                    int c2 = clusterIndices[k];
                    double dist = distances[distanceIndex(c1, c2)];
                    if (dist < minDist) {
                        minDist = dist;
                        minIndex = j * numPoints + k - (j + 1) * (j + 2) / 2;
                    }
                }
            }

            int c1 = minIndex / numPoints;
            int c2 = minIndex % numPoints;
            if (c2 < c1) {
                int tmp = c1;
                c1 = c2;
                c2 = tmp;
            }

            clusterIndices[c1] = numClusters;
            for (int j = c1 + 1; j < numClusters; j++) {
                clusterIndices[j] = clusterIndices[j + 1];
            }
            clusterIndices[c2 - 1] = numClusters;

            for (int j = 0; j < numPoints; j++) {
                if (clusterIndices[j] == numClusters) {
                    sortedIndices[j] = i + numPoints;
                }
            }
            numClusters--;
        }

        sortedIndices[numPoints - 1] = 0;
        return sortedIndices;
    }

    private int distanceIndex(int i, int j) {
        if (i < j) {
            int tmp = i;
            i = j;
            j = tmp;
        }
        return i * (i - 1) / 2 + j;
    }

    private double calculateDistance(double[] p1, double[] p2) {
        double sum = 0;
        for (int i = 0; i < p1.length; i++) {
            double diff = p1[i] - p2[i];
            sum += diff * diff;
        }
        return Math.sqrt(sum);
    }

}
